package fr.insee.rmes.modules.ddi.operations_mirror.domain.services;

import fr.insee.rmes.modules.commons.hexagonal.DomainService;
import fr.insee.rmes.modules.ddi.operations_mirror.domain.model.DdiMirrorIdentity;
import fr.insee.rmes.modules.ddi.operations_mirror.domain.model.DdiShortName;
import fr.insee.rmes.modules.ddi.operations_mirror.domain.port.clientside.OperationsMirrorService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Citation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CogsDate;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CategoryScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CodeListScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Group;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4LogicalProduct;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4ManagedRepresentationScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4VariableScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangString;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.GroupService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.StudyUnitService;
import fr.insee.rmes.modules.operation.domain.event.BilingualLabel;
import fr.insee.rmes.modules.operation.domain.event.OperationSaved;
import fr.insee.rmes.modules.operation.domain.event.SeriesSaved;
import fr.insee.rmes.modules.operation.operations.domain.port.serverside.OperationIrisPort;
import fr.insee.rmes.modules.operation.series.domain.port.serverside.SeriesIrisPort;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Traduit les événements du domaine « opérations » en objets DDI.
 * <p>
 * Le dépôt RDF reste la source de vérité : chaque écriture y est rejouée à l'identique côté DDI,
 * sur un objet dont l'identifiant est dérivé de l'IRI de la ressource ({@link DdiMirrorIdentity}),
 * si bien qu'une création et une modification empruntent le même chemin. La version de l'objet DDI
 * n'est jamais incrémentée : on réécrit toujours celle qui est déjà en place.
 */
@DomainService
public class DomainOperationsMirrorService implements OperationsMirrorService {

    private static final Logger logger = LoggerFactory.getLogger(DomainOperationsMirrorService.class);

    private static final String SERIES_TYPE_OF_GROUP = "insee:StatisticalOperationSeries";
    private static final String FIRST_VERSION = "1";

    private static final String LOGICAL_PRODUCT_ROLE = "logicalproduct";
    private static final String VARIABLE_SCHEME_ROLE = "variablescheme";
    private static final String LOGICAL_PRODUCT_NAME_PREFIX = "LP-";
    private static final String VARIABLE_SCHEME_NAME_PREFIX = "VS-";
    private static final String VARIABLE_SCHEME_LABEL_PREFIX = "Ensemble de variables ";
    private static final String CODE_LIST_SCHEME_ROLE = "codelistscheme";
    private static final String CATEGORY_SCHEME_ROLE = "categoryscheme";
    private static final String MANAGED_REPRESENTATION_SCHEME_ROLE = "managedrepresentationscheme";
    private static final String CODE_LIST_SCHEME_LABEL_PREFIX = "Ensemble de listes de codes ";
    private static final String CATEGORY_SCHEME_LABEL_PREFIX = "Ensemble de catégories ";
    private static final String MANAGED_REPRESENTATION_SCHEME_LABEL_PREFIX = "Ensemble de représentations ";

    private final GroupService groupService;
    private final StudyUnitService studyUnitService;
    private final DDIService ddiService;
    private final OperationIrisPort operationIrisPort;
    private final SeriesIrisPort seriesIrisPort;
    private final String agencyId;
    private final List<String> languages;

    public DomainOperationsMirrorService(
            GroupService groupService,
            StudyUnitService studyUnitService,
            DDIService ddiService,
            OperationIrisPort operationIrisPort,
            SeriesIrisPort seriesIrisPort,
            String agencyId,
            List<String> languages) {
        this.groupService = groupService;
        this.studyUnitService = studyUnitService;
        this.ddiService = ddiService;
        this.operationIrisPort = operationIrisPort;
        this.seriesIrisPort = seriesIrisPort;
        this.agencyId = agencyId;
        this.languages = languages;
    }

    @Override
    public void mirror(SeriesSaved event) {
        Optional<Ddi4Group> existing = findSeriesGroup(event.iri(), event.id());
        String groupAgency = existing.map(Ddi4Group::agency).orElse(agencyId);
        String groupId = existing.map(Ddi4Group::id).orElse(DdiMirrorIdentity.of(event.iri()));
        String version = existing.map(Ddi4Group::version).orElse(FIRST_VERSION);
        logger.info("Mirroring series {} as DDI group {} (version {})", event.iri(), groupId, version);

        // Comme pour une opération, le LogicalProduct et ses schemes passent avant le Group qui les
        // référence. Un Group qui a déjà le sien (créé par l'init, ou à un précédent enregistrement)
        // le garde : on n'en fabrique pas un second.
        String shortLabel = shortLabelOf(event.prefLabel(), event.altLabel());
        List<Reference> carried = existing.map(Ddi4Group::logicalProductReference)
                .filter(references -> !references.isEmpty())
                .orElse(null);
        List<Reference> logicalProducts;
        if (carried == null) {
            logicalProducts = List.of(createGroupLogicalProduct(event.iri(), shortLabel));
        } else {
            carried.forEach(reference -> relabelGroupLogicalProduct(reference, shortLabel));
            logicalProducts = carried;
        }

        groupService.createOrUpdate(new Ddi4Group(
                Ddi4Group.TYPE_NAME,
                now(),
                DdiMirrorIdentity.urn(groupAgency, groupId, version),
                groupAgency,
                groupId,
                version,
                null,
                citationOf(event.prefLabel(), event.altLabel()),
                existing.map(Ddi4Group::studyUnitReference).orElse(null),
                seriesIrisOf(existing, event.iri()),
                SERIES_TYPE_OF_GROUP,
                logicalProducts));
    }

    @Override
    public void mirror(OperationSaved event) {
        String mirrorId = DdiMirrorIdentity.of(event.iri());
        Optional<Ddi4StudyUnit> existing = studyUnitService.find(agencyId, mirrorId);
        boolean mirroredUnderAnotherIdentifier = false;
        if (existing.isEmpty()) {
            existing = studyUnitService.findMirroring(operationIrisPort.irisOf(event.id()));
            mirroredUnderAnotherIdentifier = existing.isPresent();
        }
        String studyUnitAgency = existing.map(Ddi4StudyUnit::agency).orElse(agencyId);
        String studyUnitId = existing.map(Ddi4StudyUnit::id).orElse(mirrorId);
        String version = existing.map(Ddi4StudyUnit::version).orElse(FIRST_VERSION);
        String shortLabel = shortLabelOf(event.prefLabel(), event.altLabel());
        logger.info("Mirroring operation {} as DDI study unit {}", event.iri(), studyUnitId);

        // La VariableScheme avant le LogicalProduct qui la classe, lui-même avant la StudyUnit qui le
        // classe : Colectica fabrique des coquilles vides pour les items référencés qu'il ne connaît
        // pas encore, et ces coquilles ne se laissent pas réécrire à version égale.
        List<Reference> carried = mirroredUnderAnotherIdentifier
                ? existing.map(Ddi4StudyUnit::logicalProductReferences)
                        .filter(references -> !references.isEmpty())
                        .orElse(null)
                : null;
        List<Reference> logicalProducts =
                carried != null ? carried : List.of(createStudyUnitLogicalProduct(event.iri(), shortLabel));

        studyUnitService.createOrUpdate(new Ddi4StudyUnit(
                Ddi4StudyUnit.TYPE_NAME,
                now(),
                DdiMirrorIdentity.urn(studyUnitAgency, studyUnitId, version),
                studyUnitAgency,
                studyUnitId,
                version,
                new Citation(langStrings(event.prefLabel())),
                existing.map(Ddi4StudyUnit::operationIri)
                        .filter(iri -> !iri.isBlank())
                        .orElse(event.iri()),
                existing.map(Ddi4StudyUnit::physicalInstanceReferences).orElse(null),
                logicalProducts));

        if (event.seriesIri() != null) {
            fileUnderSeriesGroup(
                    event.seriesIri(),
                    event.seriesId(),
                    Reference.of(studyUnitAgency, studyUnitId, version, "StudyUnit"));
        }
    }

    /**
     * Crée la VariableScheme de l'opération puis le LogicalProduct qui la classe, et rend la
     * référence vers ce LogicalProduct. Tous deux portent un {@code Name} dérivé du nom court de
     * l'opération, distinct de leur libellé.
     */
    private Reference createStudyUnitLogicalProduct(String operationIri, String shortLabel) {
        String variableSchemeId = DdiMirrorIdentity.of(operationIri, VARIABLE_SCHEME_ROLE);
        Optional<Ddi4VariableScheme> existingVariableScheme = ddiService.findVariableScheme(agencyId, variableSchemeId);
        ddiService.createVariableScheme(new Ddi4VariableScheme(
                Ddi4VariableScheme.TYPE_NAME,
                now(),
                DdiMirrorIdentity.urn(agencyId, variableSchemeId, FIRST_VERSION),
                agencyId,
                variableSchemeId,
                FIRST_VERSION,
                labelIn(languages.get(0), VARIABLE_SCHEME_LABEL_PREFIX + shortLabel),
                existingVariableScheme
                        .map(Ddi4VariableScheme::variableReference)
                        .orElse(List.of()),
                DdiShortName.prefixed(VARIABLE_SCHEME_NAME_PREFIX, shortLabel),
                existingVariableScheme
                        .map(Ddi4VariableScheme::variableGroupReference)
                        .orElse(null)));

        String logicalProductId = DdiMirrorIdentity.of(operationIri, LOGICAL_PRODUCT_ROLE);
        ddiService.createLogicalProduct(new Ddi4LogicalProduct(
                Ddi4LogicalProduct.TYPE_NAME,
                now(),
                DdiMirrorIdentity.urn(agencyId, logicalProductId, FIRST_VERSION),
                agencyId,
                logicalProductId,
                FIRST_VERSION,
                labelIn(languages.get(0), shortLabel),
                null,
                null,
                List.of(Reference.of(agencyId, variableSchemeId, FIRST_VERSION, "VariableScheme")),
                null,
                DdiShortName.prefixed(LOGICAL_PRODUCT_NAME_PREFIX, shortLabel)));

        return Reference.of(agencyId, logicalProductId, FIRST_VERSION, "LogicalProduct");
    }

    /**
     * Classe la StudyUnit sous le Group de sa série, si elle ne l'est pas déjà. Le Group n'est
     * réécrit que lorsque la référence y manque : une simple modification de libellé d'opération ne
     * doit pas faire bouger le Group.
     */
    private void fileUnderSeriesGroup(String seriesIri, String seriesId, Reference studyUnitReference) {
        String studyUnitId = studyUnitReference.id();
        Optional<Ddi4Group> group = findSeriesGroup(seriesIri, seriesId);
        if (group.isEmpty()) {
            logger.warn(
                    "No DDI group for series {}: study unit {} stays unfiled until the series is saved again",
                    seriesIri,
                    studyUnitId);
            return;
        }

        List<Reference> filed = group.get().studyUnitReference() == null
                ? List.of()
                : group.get().studyUnitReference();
        if (filed.stream().anyMatch(reference -> studyUnitId.equals(reference.id()))) {
            return;
        }

        List<Reference> updated = new ArrayList<>(filed);
        updated.add(studyUnitReference);
        groupService.createOrUpdate(new Ddi4Group(
                Ddi4Group.TYPE_NAME,
                now(),
                DdiMirrorIdentity.urn(
                        group.get().agency(), group.get().id(), group.get().version()),
                group.get().agency(),
                group.get().id(),
                group.get().version(),
                null,
                group.get().citation(),
                updated,
                group.get().seriesIris(),
                group.get().typeOfGroup(),
                group.get().logicalProductReference()));
    }

    /**
     * Crée les schemes (initialement vides) du Group d'une série — CodeListScheme, CategoryScheme,
     * ManagedRepresentationScheme — puis le LogicalProduct qui les classe, et rend la référence vers
     * ce LogicalProduct. La VariableScheme n'en fait pas partie : elle vit dans le LogicalProduct de
     * chaque StudyUnit.
     */
    private Reference createGroupLogicalProduct(String seriesIri, String shortLabel) {
        String codeListSchemeId = DdiMirrorIdentity.of(seriesIri, CODE_LIST_SCHEME_ROLE);
        ddiService.createCodeListScheme(new Ddi4CodeListScheme(
                Ddi4CodeListScheme.TYPE_NAME,
                now(),
                DdiMirrorIdentity.urn(agencyId, codeListSchemeId, FIRST_VERSION),
                agencyId,
                codeListSchemeId,
                FIRST_VERSION,
                labelIn(languages.get(0), CODE_LIST_SCHEME_LABEL_PREFIX + shortLabel),
                List.of()));

        String categorySchemeId = DdiMirrorIdentity.of(seriesIri, CATEGORY_SCHEME_ROLE);
        ddiService.createCategoryScheme(new Ddi4CategoryScheme(
                Ddi4CategoryScheme.TYPE_NAME,
                now(),
                DdiMirrorIdentity.urn(agencyId, categorySchemeId, FIRST_VERSION),
                agencyId,
                categorySchemeId,
                FIRST_VERSION,
                labelIn(languages.get(0), CATEGORY_SCHEME_LABEL_PREFIX + shortLabel),
                List.of()));

        String managedRepresentationSchemeId = DdiMirrorIdentity.of(seriesIri, MANAGED_REPRESENTATION_SCHEME_ROLE);
        ddiService.createManagedRepresentationScheme(new Ddi4ManagedRepresentationScheme(
                Ddi4ManagedRepresentationScheme.TYPE_NAME,
                now(),
                DdiMirrorIdentity.urn(agencyId, managedRepresentationSchemeId, FIRST_VERSION),
                agencyId,
                managedRepresentationSchemeId,
                FIRST_VERSION,
                labelIn(languages.get(0), MANAGED_REPRESENTATION_SCHEME_LABEL_PREFIX + shortLabel),
                List.of()));

        String logicalProductId = DdiMirrorIdentity.of(seriesIri, LOGICAL_PRODUCT_ROLE);
        ddiService.createLogicalProduct(new Ddi4LogicalProduct(
                Ddi4LogicalProduct.TYPE_NAME,
                now(),
                DdiMirrorIdentity.urn(agencyId, logicalProductId, FIRST_VERSION),
                agencyId,
                logicalProductId,
                FIRST_VERSION,
                labelIn(languages.get(0), shortLabel),
                List.of(Reference.of(agencyId, codeListSchemeId, FIRST_VERSION, "CodeListScheme")),
                List.of(Reference.of(agencyId, categorySchemeId, FIRST_VERSION, "CategoryScheme")),
                null,
                List.of(Reference.of(
                        agencyId, managedRepresentationSchemeId, FIRST_VERSION, "ManagedRepresentationScheme")),
                DdiShortName.prefixed(LOGICAL_PRODUCT_NAME_PREFIX, shortLabel)));

        return Reference.of(agencyId, logicalProductId, FIRST_VERSION, "LogicalProduct");
    }

    /**
     * Reporte le nom court de la série sur le LogicalProduct déjà en place et sur ses schemes. Chaque
     * objet est relu puis réécrit à l'identique, version comprise : seuls son libellé dans la langue
     * principale et son {@code Name} changent, si bien que ce qu'il classe (listes de codes,
     * catégories, représentations) reste en place. Un objet déjà à jour n'est pas réécrit.
     */
    private void relabelGroupLogicalProduct(Reference reference, String shortLabel) {
        if (shortLabel == null || shortLabel.isBlank()) {
            return;
        }
        Optional<Ddi4LogicalProduct> found = ddiService.findLogicalProduct(reference.agency(), reference.id());
        if (found.isEmpty()) {
            logger.warn("Logical product {} of a series group not found: its label is left as is", reference.id());
            return;
        }
        Ddi4LogicalProduct logicalProduct = found.get();
        relabelSchemes(logicalProduct, shortLabel);

        List<LangString> label = relabelled(logicalProduct.label(), shortLabel);
        String name = DdiShortName.prefixed(LOGICAL_PRODUCT_NAME_PREFIX, shortLabel);
        if (label.equals(logicalProduct.label()) && Objects.equals(name, logicalProduct.name())) {
            return;
        }
        ddiService.createLogicalProduct(new Ddi4LogicalProduct(
                logicalProduct.type(),
                now(),
                logicalProduct.urn(),
                logicalProduct.agency(),
                logicalProduct.id(),
                logicalProduct.version(),
                label,
                logicalProduct.codeListSchemeReference(),
                logicalProduct.categorySchemeReference(),
                logicalProduct.variableSchemeReference(),
                logicalProduct.managedRepresentationSchemeReference(),
                name));
    }

    private void relabelSchemes(Ddi4LogicalProduct logicalProduct, String shortLabel) {
        for (Reference reference : orEmpty(logicalProduct.codeListSchemeReference())) {
            ddiService.findCodeListScheme(reference.agency(), reference.id()).ifPresent(scheme -> {
                List<LangString> label = relabelled(scheme.label(), CODE_LIST_SCHEME_LABEL_PREFIX + shortLabel);
                if (!label.equals(scheme.label())) {
                    ddiService.createCodeListScheme(new Ddi4CodeListScheme(
                            scheme.type(),
                            now(),
                            scheme.urn(),
                            scheme.agency(),
                            scheme.id(),
                            scheme.version(),
                            label,
                            scheme.codeListReference()));
                }
            });
        }
        for (Reference reference : orEmpty(logicalProduct.categorySchemeReference())) {
            ddiService.findCategoryScheme(reference.agency(), reference.id()).ifPresent(scheme -> {
                List<LangString> label = relabelled(scheme.label(), CATEGORY_SCHEME_LABEL_PREFIX + shortLabel);
                if (!label.equals(scheme.label())) {
                    ddiService.createCategoryScheme(new Ddi4CategoryScheme(
                            scheme.type(),
                            now(),
                            scheme.urn(),
                            scheme.agency(),
                            scheme.id(),
                            scheme.version(),
                            label,
                            scheme.categoryReference()));
                }
            });
        }
        for (Reference reference : orEmpty(logicalProduct.managedRepresentationSchemeReference())) {
            ddiService
                    .findManagedRepresentationScheme(reference.agency(), reference.id())
                    .ifPresent(scheme -> {
                        List<LangString> label =
                                relabelled(scheme.label(), MANAGED_REPRESENTATION_SCHEME_LABEL_PREFIX + shortLabel);
                        if (!label.equals(scheme.label())) {
                            ddiService.createManagedRepresentationScheme(new Ddi4ManagedRepresentationScheme(
                                    scheme.type(),
                                    now(),
                                    scheme.urn(),
                                    scheme.agency(),
                                    scheme.id(),
                                    scheme.version(),
                                    label,
                                    scheme.managedRepresentationReference()));
                        }
                    });
        }
    }

    /**
     * Le libellé {@code existing} dont la valeur dans la langue principale devient {@code value} ; les
     * autres langues sont gardées telles quelles.
     */
    private List<LangString> relabelled(List<LangString> existing, String value) {
        String language = languages.get(0);
        List<LangString> label = new ArrayList<>();
        label.add(new LangString(language, value));
        for (LangString other : orEmpty(existing)) {
            if (!language.equals(other.language())) {
                label.add(other);
            }
        }
        return label;
    }

    private static <T> List<T> orEmpty(List<T> values) {
        return values == null ? List.of() : values;
    }

    /**
     * Le nom court de la ressource, sur lequel se construisent les libellés et les noms de son
     * LogicalProduct et de ses schemes. À défaut de nom court, le libellé long en tient lieu : ces
     * objets ont besoin d'un libellé quoi qu'il arrive.
     */
    private static String shortLabelOf(BilingualLabel prefLabel, BilingualLabel altLabel) {
        if (altLabel != null && !altLabel.isEmpty()) {
            return altLabel.lg1() != null ? altLabel.lg1() : altLabel.lg2();
        }
        return prefLabel == null ? "" : prefLabel.lg1();
    }

    private static List<LangString> labelIn(String language, String value) {
        return value == null || value.isBlank() ? null : List.of(new LangString(language, value));
    }

    /**
     * Les IRIs de série que porte le Group, celle de l'événement comprise.
     * <p>
     * Ces {@code r:UserID} sont la clé par laquelle les stamps des utilisateurs sont résolus : un
     * Group qui en référence plusieurs ne doit pas perdre les autres parce qu'une seule série vient
     * d'être enregistrée.
     */
    private Optional<Ddi4Group> findSeriesGroup(String seriesIri, String seriesId) {
        Optional<Ddi4Group> group = groupService.find(agencyId, DdiMirrorIdentity.of(seriesIri));
        if (group.isPresent() || seriesId == null) {
            return group;
        }
        return groupService.findMirroring(seriesIrisPort.irisOf(seriesId));
    }

    private static List<String> seriesIrisOf(Optional<Ddi4Group> existing, String seriesIri) {
        List<String> carried = existing.map(Ddi4Group::seriesIris).orElse(null);
        if (carried == null || carried.isEmpty()) {
            return List.of(seriesIri);
        }
        if (carried.contains(seriesIri)) {
            return carried;
        }
        List<String> merged = new ArrayList<>(carried);
        merged.add(seriesIri);
        return merged;
    }

    /**
     * Le libellé long devient le titre, le libellé court le titre alternatif. Une langue sans
     * libellé n'est pas écrite, et une citation sans titre alternatif n'en porte aucun plutôt qu'une
     * liste vide : le JSON DDI4 ne tolère pas de champ nul et l'XML DDI 3.3 pas d'élément vide.
     */
    private Citation citationOf(BilingualLabel prefLabel, BilingualLabel altLabel) {
        return new Citation(langStrings(prefLabel), langStrings(altLabel));
    }

    private List<LangString> langStrings(BilingualLabel label) {
        if (label == null || label.isEmpty()) {
            return null;
        }
        List<LangString> values = new ArrayList<>();
        addIfPresent(values, languages.get(0), label.lg1());
        if (languages.size() > 1) {
            addIfPresent(values, languages.get(1), label.lg2());
        }
        return values;
    }

    private static void addIfPresent(List<LangString> values, String language, String value) {
        if (value != null && !value.isBlank()) {
            values.add(new LangString(language, value));
        }
    }

    private static CogsDate now() {
        return CogsDate.ofDateTime(ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
    }
}
