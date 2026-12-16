package fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica;

import static fr.insee.rmes.domain.logging.LogSanitizer.forLog;
import static fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.ColecticaItemTypes.CODE_LIST_SCHEME;
import static fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.ColecticaItemTypes.GROUP;
import static fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.ColecticaItemTypes.LOGICAL_PRODUCT;
import static fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.ColecticaItemTypes.PHYSICAL_INSTANCE;
import static fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.ColecticaItemTypes.STUDY_UNIT;

import fr.insee.rmes.colectica.client.ColecticaClient;
import fr.insee.rmes.colectica.client.ItemReference;
import fr.insee.rmes.colectica.client.RelationshipDirection;
import fr.insee.rmes.colectica.client.dto.ColecticaAdvancedItem;
import fr.insee.rmes.colectica.client.dto.ColecticaAdvancedResponse;
import fr.insee.rmes.colectica.client.dto.ColecticaItem;
import fr.insee.rmes.colectica.client.dto.ColecticaItemResponse;
import fr.insee.rmes.colectica.client.dto.ColecticaResponse;
import fr.insee.rmes.colectica.client.dto.GetDescriptionsRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.StudyUnitNotFoundException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi3Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Group;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4PhysicalInstance;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnitResponse;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.OperationStudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialCodeListScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialGroup;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialLogicalProduct;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialPhysicalInstance;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialStudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceParents;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceSearchRow;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDI3toDDI4ConverterService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.HttpClientErrorException;

/**
 * Listings et recherches du catalogue Colectica : tout ce qui s'obtient par un {@code _query} global
 * ou par une marche de relations, sans passer par la conversion DDI3 → DDI4.
 */
class ColecticaCatalogRepository {

    private static final Logger logger = LoggerFactory.getLogger(ColecticaCatalogRepository.class);

    /**
     * Appels {@code bysubject} simultanés au plus pendant la construction des lignes de recherche :
     * assez pour ne plus payer la somme des allers-retours, pas assez pour saturer Colectica.
     */
    private static final int MAX_CONCURRENT_DESCENTS = 8;

    private final Semaphore descentPermits = new Semaphore(MAX_CONCURRENT_DESCENTS);

    private final ColecticaConfiguration.ColecticaInstanceConfiguration instanceConfiguration;
    private final ColecticaClient colecticaClient;
    private final ColecticaLabels labels;
    private final DDI3toDDI4ConverterService ddi3ToDdi4Converter;
    private final StudyUnitsByOperationIndex studyUnitsByOperation;

    ColecticaCatalogRepository(
            ColecticaConfiguration.ColecticaInstanceConfiguration instanceConfiguration,
            ColecticaClient colecticaClient,
            ColecticaLabels labels,
            DDI3toDDI4ConverterService ddi3ToDdi4Converter,
            Executor refreshExecutor) {
        this.instanceConfiguration = instanceConfiguration;
        this.colecticaClient = colecticaClient;
        this.labels = labels;
        this.ddi3ToDdi4Converter = ddi3ToDdi4Converter;
        this.studyUnitsByOperation = new StudyUnitsByOperationIndex(this::loadStudyUnits, refreshExecutor);
    }

    Optional<Ddi4StudyUnit> findStudyUnitMirroring(Collection<String> operationIris) {
        return latestXmlMirroring(itemType(STUDY_UNIT), operationIris).map(ddi3ToDdi4Converter::toStudyUnit);
    }

    Optional<Ddi4Group> findGroupMirroring(Collection<String> seriesIris) {
        return latestXmlMirroring(itemType(GROUP), seriesIris).map(ddi3ToDdi4Converter::toGroup);
    }

    private Optional<String> latestXmlMirroring(String itemTypeUuid, Collection<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Optional.empty();
        }
        ColecticaResponse response = colecticaClient.queryByUserIds(List.of(itemTypeUuid), List.copyOf(userIds));
        if (response == null || response.results() == null) {
            return Optional.empty();
        }
        return ColecticaItems.latestVersions(response.results()).stream()
                .findFirst()
                .map(item ->
                        colecticaClient.getItem(item.agencyId(), item.identifier(), String.valueOf(item.version())))
                .map(ColecticaItemResponse::item);
    }

    /** Calcule le cache opération → StudyUnits (au démarrage) ; les erreurs de Colectica remontent. */
    int refreshStudyUnitsByOperation() {
        return studyUnitsByOperation.refresh().size();
    }

    /** Recalcule le cache opération → StudyUnits en tâche de fond (après une écriture de PhysicalInstance). */
    void refreshStudyUnitsByOperationAsync() {
        studyUnitsByOperation.refreshAsync();
    }

    /**
     * Recalcule le cache opération → StudyUnits avant de rendre la main, pour que la lecture qui suit
     * l'écriture voie déjà le nouveau fichier. Un échec est journalisé : l'écriture reste faite et le
     * cache précédent reste servi.
     */
    void refreshStudyUnitsByOperationNow() {
        try {
            studyUnitsByOperation.refresh();
        } catch (RuntimeException e) {
            logger.warn("StudyUnits by operation cache refresh failed: {}", e.getMessage());
        }
    }

    /** Une StudyUnit et les PhysicalInstances qu'elle référence, telles que Colectica les renvoie. */
    private record StudyUnitFragments(ColecticaItemResponse studyUnit, List<ColecticaItemResponse> physicalInstances) {
        List<String> fragmentXmls() {
            List<String> xmls = new ArrayList<>();
            xmls.add(studyUnit.item());
            xmls.addAll(ColecticaItems.fragmentXmls(physicalInstances));
            return xmls;
        }
    }

    /** Fabrique d'un « partial » à partir des colonnes communes à tous les listings. */
    @FunctionalInterface
    private interface PartialFactory<T> {
        T create(String id, String label, Date versionDate, String agency);
    }

    List<PartialPhysicalInstance> getPhysicalInstances() {
        logger.info("Getting physical instances from Colectica API via HTTP (primary instance)");
        return queryPartials(itemType(PHYSICAL_INSTANCE), PartialPhysicalInstance::new);
    }

    List<PartialLogicalProduct> getLogicalProducts() {
        logger.info("Getting logical products from Colectica API via HTTP (primary instance)");
        return queryPartials(itemType(LOGICAL_PRODUCT), PartialLogicalProduct::new);
    }

    List<PartialStudyUnit> getStudyUnits() {
        logger.info("Getting study units from Colectica API via HTTP");
        return queryPartials(itemType(STUDY_UNIT), PartialStudyUnit::new);
    }

    /**
     * {@code _query} global de tous les CodeListSchemes, qui porte les libellés (contrairement aux
     * descriptions de relation). Sert aussi à résoudre les libellés des schemes d'un logical product.
     */
    List<PartialCodeListScheme> getCodeListSchemes() {
        logger.info("Getting code list schemes from Colectica API via HTTP (primary instance)");
        return queryPartials(itemType(CODE_LIST_SCHEME), PartialCodeListScheme::new);
    }

    /**
     * Les groupes, avec leurs {@code seriesIris} : les libellés viennent du {@code _query}, les IRI
     * de série d'un unique {@code item/_getList} sur l'ensemble des groupes.
     */
    List<PartialGroup> getGroups() {
        logger.info("Getting groups from Colectica API via HTTP");

        List<ColecticaItem> groups = latestItemsOfType(itemType(GROUP));
        if (groups.isEmpty()) {
            return List.of();
        }
        Map<String, List<String>> seriesIrisByGroupId = seriesIrisByGroupId(groups);

        return groups.stream()
                .map(item -> new PartialGroup(
                        item.identifier(),
                        labels.of(item),
                        ColecticaDates.parse(item.versionDate()),
                        item.agencyId(),
                        seriesIrisByGroupId.getOrDefault(item.identifier(), List.of())))
                .toList();
    }

    /** La dernière version de chaque item du type donné ({@code _query}, dépréciés exclus). */
    private List<ColecticaItem> latestItemsOfType(String itemType) {
        ColecticaResponse response = colecticaClient.query(List.of(itemType));
        if (response == null || response.results() == null) {
            return List.of();
        }
        return ColecticaItems.latestVersions(response.results());
    }

    private Map<String, List<String>> seriesIrisByGroupId(List<ColecticaItem> groups) {
        ColecticaItemResponse[] itemResponses = colecticaClient.getDescriptions(ColecticaItems.identifiersOf(groups));
        Map<String, List<String>> seriesIrisByGroupId = new HashMap<>();
        if (itemResponses != null) {
            for (ColecticaItemResponse itemResponse : itemResponses) {
                seriesIrisByGroupId.put(
                        itemResponse.identifier(),
                        ColecticaXml.userIds(itemResponse.item()).stream()
                                .filter(iri -> !iri.isBlank())
                                .toList());
            }
        }
        return seriesIrisByGroupId;
    }

    /**
     * Même listing que {@link #getPhysicalInstances()} mais issu de l'endpoint {@code _query/advanced}
     * de Colectica, qui renvoie les sacs de propriétés par item (en particulier
     * {@code DateProperties.versionDate}).
     */
    List<PartialPhysicalInstance> getPhysicalInstancesViaAdvancedQuery() {
        logger.info("Getting physical instances from Colectica API via HTTP (_query/advanced)");

        return toPartialPhysicalInstances(latestAdvancedPhysicalInstances());
    }

    private List<ColecticaAdvancedItem> latestAdvancedPhysicalInstances() {
        ColecticaAdvancedResponse response = colecticaClient.queryAdvanced(List.of(itemType(PHYSICAL_INSTANCE)));

        if (response == null || response.results() == null) {
            return List.of();
        }
        return ColecticaItems.latestAdvancedVersions(response.results());
    }

    private List<PartialPhysicalInstance> toPartialPhysicalInstances(List<ColecticaAdvancedItem> items) {
        return items.stream()
                .map(item -> new PartialPhysicalInstance(
                        item.identifier(), labels.ofAdvanced(item), advancedVersionDate(item), item.agencyId()))
                .toList();
    }

    /** Première valeur de {@code DateProperties.versionDate}, en UTC tronquée à la seconde. */
    private Date advancedVersionDate(ColecticaAdvancedItem item) {
        if (item.dateProperties() == null) {
            return null;
        }
        List<String> versionDates = item.dateProperties().get("versionDate");
        if (versionDates == null || versionDates.isEmpty()) {
            return null;
        }
        return ColecticaDates.parse(versionDates.getFirst());
    }

    /**
     * Descente {@code bysubject} Group → StudyUnit → PhysicalInstance. Bien moins d'appels que la
     * remontée par PI (qui coûtait 2 requêtes relationnelles par instance) : un appel par groupe
     * ramène toutes ses StudyUnits (avec leurs libellés via {@code findRelatedItems}), puis un appel
     * par StudyUnit ramène les références de ses PhysicalInstances. Les libellés et la
     * {@code versionDate} des PI proviennent de la requête avancée globale (un seul appel), qui sert
     * aussi à inclure les PI orphelines (rattachées à aucune StudyUnit) avec des parents {@code null}.
     * <p>
     * Chaque descente lit les relations de la <em>dernière</em> version du groupe puis de la
     * StudyUnit : sans version, Colectica renvoie les relations de toutes les versions, et une
     * StudyUnit retirée d'un groupe par une nouvelle version y resterait rattachée. La dernière
     * version d'une StudyUnit vient d'un {@code _query} global, car le groupe peut en référencer une
     * plus ancienne ; à défaut (StudyUnit dépréciée), on garde la version renvoyée par la relation.
     */
    List<PhysicalInstanceSearchRow> getPhysicalInstanceSearchRows() {
        logger.info(
                "Building physical instance advanced-search rows (bysubject descent Group -> StudyUnit -> PhysicalInstance)");
        String physicalInstanceType = itemType(PHYSICAL_INSTANCE);

        List<ColecticaAdvancedItem> advancedPhysicalInstances = latestAdvancedPhysicalInstances();
        Map<String, PartialPhysicalInstance> piByKey = new LinkedHashMap<>();
        for (PartialPhysicalInstance pi : toPartialPhysicalInstances(advancedPhysicalInstances)) {
            piByKey.put(ColecticaItems.key(pi.agency(), pi.id()), pi);
        }

        List<PhysicalInstanceSearchRow> rows = new ArrayList<>();
        Set<String> attachedKeys = new HashSet<>();

        Map<String, ColecticaItem> latestStudyUnitByKey = new HashMap<>();
        for (ColecticaItem studyUnit : latestItemsOfType(itemType(STUDY_UNIT))) {
            latestStudyUnitByKey.put(ColecticaItems.key(studyUnit.agencyId(), studyUnit.identifier()), studyUnit);
        }

        // Deux vagues d'appels parallèles, relues dans l'ordre de soumission : les lignes sortent
        // dans le même ordre qu'en série. Pas d'imbrication, sans quoi une tâche de groupe tiendrait
        // un permis en attendant ses StudyUnits.
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<ColecticaItem> groups = latestItemsOfType(itemType(GROUP));
            List<Future<List<ColecticaItem>>> studyUnitsPerGroup = groups.stream()
                    .map(group -> executor.submit(() ->
                            throttled(() -> ColecticaItems.latestVersions(colecticaClient.findRelatedItems(
                                    RelationshipDirection.BY_SUBJECT,
                                    ColecticaItems.itemRef(group),
                                    group.version(),
                                    List.of(itemType(STUDY_UNIT)))))))
                    .toList();

            List<StudyUnitDescent> descents = new ArrayList<>();
            for (int i = 0; i < groups.size(); i++) {
                ColecticaItem group = groups.get(i);
                String groupLabel = labels.of(group);
                for (ColecticaItem referenced : awaitDescent(studyUnitsPerGroup.get(i))) {
                    ColecticaItem studyUnit = latestStudyUnitByKey.getOrDefault(
                            ColecticaItems.key(referenced.agencyId(), referenced.identifier()), referenced);
                    descents.add(new StudyUnitDescent(
                            group,
                            groupLabel,
                            studyUnit,
                            executor.submit(() -> throttled(
                                    () -> ColecticaItems.distinctReferences(colecticaClient.findRelatedDescriptions(
                                            RelationshipDirection.BY_SUBJECT,
                                            ColecticaItems.itemRef(studyUnit),
                                            studyUnit.version(),
                                            List.of(physicalInstanceType)))))));
                }
            }

            List<ColecticaItem> parents = new ArrayList<>(groups);
            descents.forEach(descent -> parents.add(descent.studyUnit()));
            Map<String, String> fragmentsByKey = fragmentsByKey(parents, advancedPhysicalInstances);
            Map<String, List<String>> alternateTitlesByKey = alternateTitlesByKey(parents, fragmentsByKey);
            piByKey.replaceAll((key, pi) -> withDescription(pi, fragmentsByKey.get(key)));

            for (StudyUnitDescent descent : descents) {
                ColecticaItem group = descent.group();
                ColecticaItem studyUnit = descent.studyUnit();
                String studyUnitLabel = labels.of(studyUnit);
                for (ItemReference piRef : awaitDescent(descent.physicalInstances())) {
                    String piKey = ColecticaItems.key(piRef.agencyId(), piRef.identifier());
                    PartialPhysicalInstance pi = piByKey.get(piKey);
                    // Absente de _query/advanced (dépréciée) : la relation subsiste, la PI ne s'affiche plus.
                    if (pi == null) {
                        continue;
                    }
                    attachedKeys.add(piKey);
                    rows.add(new PhysicalInstanceSearchRow(
                            piRef.agencyId(),
                            piRef.identifier(),
                            pi.label(),
                            pi.versionDate(),
                            studyUnit.agencyId(),
                            studyUnit.identifier(),
                            studyUnitLabel,
                            group.agencyId(),
                            group.identifier(),
                            descent.groupLabel(),
                            alternateTitlesOf(alternateTitlesByKey, studyUnit),
                            alternateTitlesOf(alternateTitlesByKey, group),
                            pi.description()));
                }
            }
        }

        // PI orphelines (rattachées à aucune StudyUnit résolvable) : parents null.
        for (Map.Entry<String, PartialPhysicalInstance> entry : piByKey.entrySet()) {
            if (!attachedKeys.contains(entry.getKey())) {
                PartialPhysicalInstance pi = entry.getValue();
                rows.add(new PhysicalInstanceSearchRow(
                        pi.agency(),
                        pi.id(),
                        pi.label(),
                        pi.versionDate(),
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        List.of(),
                        List.of(),
                        pi.description()));
            }
        }
        return rows;
    }

    /**
     * Les titres alternatifs ({@code r:AlternateTitle}) des Groups et StudyUnits, absents du résumé
     * renvoyé par {@code _query} : un unique {@code item/_getList} relit leurs fragments.
     */
    private Map<String, List<String>> alternateTitlesByKey(
            List<ColecticaItem> items, Map<String, String> fragmentsByKey) {
        Map<String, List<String>> alternateTitlesByKey = new HashMap<>();
        for (ColecticaItem item : items) {
            String key = ColecticaItems.key(item.agencyId(), item.identifier());
            String fragment = fragmentsByKey.get(key);
            if (fragment != null) {
                alternateTitlesByKey.put(key, ColecticaXml.alternateTitles(fragment));
            }
        }
        return alternateTitlesByKey;
    }

    private Map<String, String> fragmentsByKey(
            List<ColecticaItem> parents, List<ColecticaAdvancedItem> physicalInstances) {
        List<GetDescriptionsRequest.IdentifierRef> identifiers = new ArrayList<>(ColecticaItems.identifiersOf(parents));
        for (ColecticaAdvancedItem pi : physicalInstances) {
            if (pi.version() != null) {
                identifiers.add(new GetDescriptionsRequest.IdentifierRef(pi.agencyId(), pi.identifier(), pi.version()));
            }
        }
        Map<String, String> fragmentsByKey = new HashMap<>();
        if (identifiers.isEmpty()) {
            return fragmentsByKey;
        }
        ColecticaItemResponse[] fragments = colecticaClient.getDescriptions(identifiers);
        if (fragments != null) {
            for (ColecticaItemResponse fragment : fragments) {
                fragmentsByKey.put(ColecticaItems.key(fragment.agencyId(), fragment.identifier()), fragment.item());
            }
        }
        return fragmentsByKey;
    }

    private PartialPhysicalInstance withDescription(PartialPhysicalInstance pi, String fragment) {
        return new PartialPhysicalInstance(
                pi.id(),
                pi.label(),
                pi.versionDate(),
                pi.agency(),
                ColecticaXml.description(fragment, labels.defaultLang()).orElse(null));
    }

    private static List<String> alternateTitlesOf(Map<String, List<String>> alternateTitlesByKey, ColecticaItem item) {
        return alternateTitlesByKey.getOrDefault(ColecticaItems.key(item.agencyId(), item.identifier()), List.of());
    }

    /** Une StudyUnit rattachée à son groupe, et la descente vers ses PI en cours. */
    private record StudyUnitDescent(
            ColecticaItem group,
            String groupLabel,
            ColecticaItem studyUnit,
            Future<List<ItemReference>> physicalInstances) {}

    /** Appel Colectica sous {@link #descentPermits} : borne la charge envoyée au serveur. */
    private <T> T throttled(Callable<T> call) throws Exception {
        descentPermits.acquire();
        try {
            return call.call();
        } finally {
            descentPermits.release();
        }
    }

    /** Résultat d'une descente ; l'exception d'origine (404 Colectica, etc.) remonte telle quelle. */
    private static <T> T awaitDescent(Future<T> descent) {
        try {
            return descent.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while building physical instance search rows", e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException("Failed to build physical instance search rows", e.getCause());
        }
    }

    /**
     * Remontée {@code byobject} PhysicalInstance ← StudyUnit ← Group. L'endpoint
     * {@code /descriptions} renvoie aussi le libellé de chaque item : les deux libellés sont donc
     * connus sans lire le Group ni la StudyUnit.
     */
    PhysicalInstanceParents getPhysicalInstanceParents(String agencyId, String id) {
        ColecticaItem studyUnitItem = firstRelated(new ItemReference(agencyId, id), itemType(STUDY_UNIT))
                .orElseThrow(() -> new StudyUnitNotFoundException(
                        "No study unit found for physical instance " + agencyId + "/" + id));

        ColecticaItem groupItem = firstRelated(ColecticaItems.itemRef(studyUnitItem), itemType(GROUP))
                .orElseThrow(() -> new RuntimeException("No group found for study unit " + studyUnitItem.agencyId()
                        + "/" + studyUnitItem.identifier()));

        return new PhysicalInstanceParents(
                studyUnitItem.agencyId(),
                studyUnitItem.identifier(),
                displayLabel(studyUnitItem),
                groupItem.agencyId(),
                groupItem.identifier(),
                displayLabel(groupItem),
                List.of());
    }

    private Optional<ColecticaItem> firstRelated(ItemReference from, String itemTypeUuid) {
        return ColecticaItems.latestVersions(
                        colecticaClient.findRelatedItems(RelationshipDirection.BY_OBJECT, from, List.of(itemTypeUuid)))
                .stream()
                .findFirst();
    }

    /** Libellé d'affichage d'un parent, ou {@code null} s'il n'en a pas (pas de repli sur l'identifiant). */
    private String displayLabel(ColecticaItem item) {
        return labels.firstNonBlank(item.itemName())
                .or(() -> labels.firstNonBlank(item.label()))
                .orElse(null);
    }

    /**
     * Le DDI 3.3 de la StudyUnit dont un {@code r:UserID} vaut {@code operationIri}, dans une unique
     * {@code <FragmentInstance>} : son fragment, suivi de ceux de ses PhysicalInstances (#1145). Avec
     * {@code modifiedSince}, seules les PhysicalInstances dont la {@code versionDate} lui est
     * supérieure ou égale sont gardées (#1176) ; la StudyUnit, elle, sort toujours.
     */
    Optional<String> findStudyUnitXmlByOperationIri(String operationIri, @Nullable Instant modifiedSince) {
        return findStudyUnitFragmentsByOperationIri(operationIri, modifiedSince)
                .map(fragments -> ColecticaXml.assembleFragmentInstance(fragments.fragmentXmls()));
    }

    /**
     * Les PhysicalInstances de toutes les StudyUnits miroirs de l'opération, libellées comme dans le
     * listing ({@link #getPhysicalInstances()}). Une référence que ce listing ignore est écartée.
     */
    List<PartialPhysicalInstance> findPhysicalInstancesByOperationIris(Collection<String> operationIris) {
        Set<String> referencedKeys = studyUnitsMirroring(operationIris).stream()
                .flatMap(studyUnit ->
                        ColecticaXml.referencedIdentifiers(studyUnit.item(), "PhysicalInstanceReference").stream())
                .map(reference -> ColecticaItems.key(reference.agencyId(), reference.identifier()))
                .collect(Collectors.toSet());
        if (referencedKeys.isEmpty()) {
            return List.of();
        }
        return getPhysicalInstances().stream()
                .filter(pi -> referencedKeys.contains(ColecticaItems.key(pi.agency(), pi.id())))
                .toList();
    }

    /**
     * Les StudyUnits miroirs de l'opération, chacune avec le Group qui la classe — là où un nouveau
     * fichier de données de l'opération doit être rangé. Une StudyUnit qu'aucun Group ne classe est
     * écartée : elle ne saurait recevoir de fichier.
     */
    List<OperationStudyUnit> findStudyUnitsByOperationIris(Collection<String> operationIris) {
        ColecticaResponse studyUnits = colecticaClient.query(List.of(itemType(STUDY_UNIT)));
        Map<String, ColecticaItem> listedByKey = studyUnits.results().stream()
                .collect(Collectors.toMap(
                        item -> ColecticaItems.key(item.agencyId(), item.identifier()),
                        Function.identity(),
                        (first, _) -> first));
        List<OperationStudyUnit> result = new ArrayList<>();
        for (ColecticaItemResponse studyUnit : studyUnitsMirroring(operationIris)) {
            ItemReference reference = new ItemReference(studyUnit.agencyId(), studyUnit.identifier());
            ColecticaItem listed = listedByKey.get(ColecticaItems.key(studyUnit.agencyId(), studyUnit.identifier()));
            firstRelated(reference, itemType(GROUP))
                    .ifPresent(group -> result.add(new OperationStudyUnit(
                            studyUnit.agencyId(),
                            studyUnit.identifier(),
                            listed == null ? null : displayLabel(listed),
                            group.agencyId(),
                            group.identifier(),
                            displayLabel(group))));
        }
        return result;
    }

    /** Les mêmes fragments, projetés en DDI 4 pour la négociation JSON (#1145). */
    Optional<Ddi4StudyUnitResponse> findStudyUnitByOperationIri(String operationIri, @Nullable Instant modifiedSince) {
        return findStudyUnitFragmentsByOperationIri(operationIri, modifiedSince).map(this::toDdi4);
    }

    private Ddi4StudyUnitResponse toDdi4(StudyUnitFragments fragments) {
        ColecticaItemResponse item = fragments.studyUnit();
        Ddi4StudyUnit studyUnit = ddi3ToDdi4Converter.toStudyUnit(item.item());
        return new Ddi4StudyUnitResponse(
                Ddi4Response.SCHEMA_ID,
                List.of(Reference.of(
                        item.agencyId(), item.identifier(), String.valueOf(item.version()), Ddi4StudyUnit.TYPE_NAME)),
                List.of(studyUnit),
                toDdi4PhysicalInstances(fragments.physicalInstances()));
    }

    private List<Ddi4PhysicalInstance> toDdi4PhysicalInstances(List<ColecticaItemResponse> physicalInstances) {
        if (physicalInstances.isEmpty()) {
            return null;
        }
        List<Ddi3Response.Ddi3Item> ddi3Items =
                physicalInstances.stream().map(ColecticaItems::toDdi3Item).toList();
        Ddi4Response converted =
                ddi3ToDdi4Converter.convertDdi3ToDdi4(new Ddi3Response(null, ddi3Items), Ddi4Response.SCHEMA_ID);
        return converted == null ? null : converted.physicalInstance();
    }

    private Optional<StudyUnitFragments> findStudyUnitFragmentsByOperationIri(
            String operationIri, @Nullable Instant modifiedSince) {
        return studyUnitsMirroring(List.of(operationIri)).stream().findFirst().map(studyUnit -> {
            List<ColecticaItemResponse> physicalInstances = dereferencePhysicalInstances(studyUnit.item());
            if (modifiedSince == null) {
                return new StudyUnitFragments(studyUnit, physicalInstances);
            }
            List<ColecticaItemResponse> modified = physicalInstances.stream()
                    .filter(pi -> isModifiedSince(pi, modifiedSince))
                    .toList();
            return new StudyUnitFragments(withPhysicalInstanceReferencesTo(studyUnit, modified), modified);
        });
    }

    /**
     * La StudyUnit ne référence plus que les PhysicalInstances retenues (#1176) : chaque référence de
     * la réponse filtrée désigne un fragment présent.
     */
    private static ColecticaItemResponse withPhysicalInstanceReferencesTo(
            ColecticaItemResponse studyUnit, List<ColecticaItemResponse> physicalInstances) {
        Set<GetDescriptionsRequest.IdentifierRef> kept = physicalInstances.stream()
                .map(pi -> new GetDescriptionsRequest.IdentifierRef(pi.agencyId(), pi.identifier(), pi.version()))
                .collect(Collectors.toSet());
        String xml = ColecticaXml.retainReferences(studyUnit.item(), "PhysicalInstanceReference", kept);
        return new ColecticaItemResponse(
                studyUnit.itemType(),
                studyUnit.agencyId(),
                studyUnit.version(),
                studyUnit.identifier(),
                xml,
                studyUnit.versionDate(),
                studyUnit.versionResponsibility(),
                studyUnit.isPublished(),
                studyUnit.isDeprecated(),
                studyUnit.isProvisional(),
                studyUnit.itemFormat());
    }

    /**
     * La date comparée est l'attribut {@code versionDate} du DDI de la PhysicalInstance, celle que lit
     * le consommateur (#1176) : la {@code versionDate} de l'enveloppe Colectica peut n'être que la date
     * d'un rechargement. L'enveloppe ne sert qu'à défaut d'attribut. Sans date lisible, rien ne prouve
     * une modification : la PhysicalInstance est écartée (la date min {@code 0001-01-01} que Colectica
     * stocke à défaut l'est aussi, étant antérieure à toute date).
     */
    private static boolean isModifiedSince(ColecticaItemResponse physicalInstance, Instant modifiedSince) {
        String ddiVersionDate = ColecticaXml.itemVersionDate(physicalInstance.item());
        Date versionDate =
                ColecticaDates.parseInstant(ddiVersionDate != null ? ddiVersionDate : physicalInstance.versionDate());
        return versionDate != null && !versionDate.toInstant().isBefore(modifiedSince);
    }

    /** Les StudyUnits dont un {@code r:UserID} vaut l'une des {@code operationIris}, dans l'ordre de Colectica. */
    private List<ColecticaItemResponse> studyUnitsMirroring(Collection<String> operationIris) {
        if (logger.isInfoEnabled()) {
            logger.info("Searching StudyUnits by operationIris: {}", forLog(String.valueOf(operationIris)));
        }
        List<ColecticaItemResponse> mirroring = studyUnitsByOperation.studyUnitsMirroring(operationIris);
        if (mirroring.isEmpty() && logger.isWarnEnabled()) {
            logger.warn("No StudyUnit matched operationIris {}", forLog(String.valueOf(operationIris)));
        }
        return mirroring;
    }

    /**
     * Toutes les StudyUnits de Colectica avec leurs {@code r:UserID}, en un {@code _query} et un seul
     * {@code item/_getList} pour tous leurs XML.
     */
    private List<StudyUnitsByOperationIndex.IndexedStudyUnit> loadStudyUnits() {
        ColecticaResponse studyUnits = colecticaClient.query(List.of(itemType(STUDY_UNIT)));
        List<GetDescriptionsRequest.IdentifierRef> identifiers = ColecticaItems.identifiersOf(studyUnits.results());
        if (identifiers.isEmpty()) {
            return List.of();
        }
        ColecticaItemResponse[] items = colecticaClient.getDescriptions(identifiers);
        if (items == null) {
            return List.of();
        }
        return Arrays.stream(items)
                .filter(Objects::nonNull)
                .map(item -> new StudyUnitsByOperationIndex.IndexedStudyUnit(
                        item, Set.copyOf(ColecticaXml.userIds(item.item()))))
                .toList();
    }

    /**
     * Les fragments des PhysicalInstances désignées par les {@code r:PhysicalInstanceReference} de la
     * StudyUnit, en un seul {@code item/_getList}. Une référence pendante est simplement absente de la
     * réponse de Colectica : elle est ignorée plutôt que de faire échouer toute la lecture.
     */
    private List<ColecticaItemResponse> dereferencePhysicalInstances(String studyUnitXml) {
        List<GetDescriptionsRequest.IdentifierRef> references =
                ColecticaXml.referencedIdentifiers(studyUnitXml, "PhysicalInstanceReference");
        if (references.isEmpty()) {
            return List.of();
        }
        ColecticaItemResponse[] items = colecticaClient.getDescriptions(references);
        if (items == null) {
            return List.of();
        }
        return Arrays.stream(items)
                .filter(Objects::nonNull)
                .filter(item -> item.item() != null)
                .toList();
    }

    /**
     * @return le XML de l'item, ou {@code null} s'il n'existe pas. Colectica répond 400 à un
     *     identifiant qui n'est pas un UUID ou à une version non numérique, 404 à un item inconnu :
     *     tous trois valent « absent » (#1671).
     */
    String getItemXml(String agency, String id, String version) {
        if (!ColecticaIdentifiers.isIdentifier(id) || (version != null && !version.matches("\\d+"))) {
            return null;
        }
        try {
            ColecticaItemResponse response = colecticaClient.getItem(agency, id, version);
            return response != null ? response.item() : null;
        } catch (HttpClientErrorException.NotFound _) {
            return null;
        }
    }

    private <T> List<T> queryPartials(String itemTypeUuid, PartialFactory<T> factory) {
        ColecticaResponse response = colecticaClient.query(List.of(itemTypeUuid));
        if (response == null || response.results() == null) {
            return List.of();
        }
        return ColecticaItems.latestVersions(response.results()).stream()
                .map(item -> factory.create(
                        item.identifier(), labels.of(item), ColecticaDates.parse(item.versionDate()), item.agencyId()))
                .toList();
    }

    private String itemType(String typeKey) {
        return instanceConfiguration.itemTypes().get(typeKey);
    }
}
