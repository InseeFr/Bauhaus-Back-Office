package fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica;

import fr.insee.rmes.colectica.client.ColecticaClient;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CategoryCodeListUsage;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CodeListVariableUsage;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CreatePhysicalInstanceRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Category;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CategoryScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CodeList;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CodeListScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Group;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4GroupResponse;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4LogicalProduct;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4ManagedMissingValuesRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4ManagedRepresentationScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4PhysicalInstance;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnitResponse;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4VariableScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.DuplicatePhysicalInstanceRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.MutualizedCodeListCodes;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.OperationStudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialCodeListScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialCodesList;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialGroup;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialLogicalProduct;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialMissingValuesRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialPhysicalInstance;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialStudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceIds;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceParents;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceSearchRow;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.ReuseVariablesRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.RolloverRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.UpdatePhysicalInstanceRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDI3toDDI4ConverterService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDI4toDDI3ConverterService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.serverside.DDIRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.web.client.HttpClientErrorException;

/**
 * Adaptateur Colectica du port {@link DDIRepository}.
 *
 * <p>La classe n'implémente aucune logique propre : elle assemble les collaborateurs de l'adaptateur
 * et leur délègue chaque opération du port. Elle reste le seul point porteur des annotations de cache
 * Spring, qui ne sont honorées que sur le bean proxifié — les déplacer dans un collaborateur les
 * rendrait inopérantes.
 *
 * <ul>
 *   <li>{@link ColecticaCatalogRepository} — listings {@code _query} et remontée des parents</li>
 *   <li>{@link ColecticaPhysicalInstanceReader} / {@link ColecticaPhysicalInstanceWriter} — lecture et
 *       écriture d'une PhysicalInstance</li>
 *   <li>{@link ColecticaSchemeFiler} — rangement des objets sous les schemes de leurs conteneurs</li>
 *   <li>{@link ColecticaGroupSetReader} — lecture d'un Group via {@code ddiset}</li>
 *   <li>{@link ColecticaCodeListRepository} / {@link ColecticaHierarchyBrowser} — listes de codes et
 *       navigation descendante</li>
 *   <li>{@link ColecticaUsageRepository} — « qui utilise cet objet ? »</li>
 *   <li>{@link ColecticaStudyUnitVariablesReader} — variables réutilisables d'une StudyUnit</li>
 *   <li>{@link ColecticaMissingValuesRepository} — valeurs sentinelles</li>
 *   <li>{@link ColecticaItemCreator} — enregistrements unitaires</li>
 * </ul>
 */
public class DDIRepositoryImpl implements DDIRepository {

    private static final Logger logger = LoggerFactory.getLogger(DDIRepositoryImpl.class);

    private final ColecticaCatalogRepository catalog;
    private final ColecticaPhysicalInstanceReader physicalInstanceReader;
    private final ColecticaPhysicalInstanceWriter physicalInstanceWriter;
    private final ColecticaGroupSetReader groupReader;
    private final ColecticaCodeListRepository codeLists;
    private final ColecticaHierarchyBrowser hierarchy;
    private final ColecticaUsageRepository usages;
    private final ColecticaStudyUnitVariablesReader studyUnitVariables;
    private final ColecticaMissingValuesRepository missingValues;
    private final ColecticaItemCreator itemCreator;
    private final ColecticaItemByIdReader itemByIdReader;
    private final PhysicalInstanceSearchRowsCache searchRowsCache;
    private final Cache mutualizedCodeListContents;
    private final String defaultLang;

    public DDIRepositoryImpl(
            ColecticaConfiguration.ColecticaInstanceConfiguration instanceConfiguration,
            DDI3toDDI4ConverterService ddi3ToDdi4Converter,
            DDI4toDDI3ConverterService ddi4ToDdi3Converter,
            ColecticaConfiguration colecticaConfiguration,
            ColecticaClient colecticaClient,
            MutualizedCodeListRefsStrategy mutualizedCodeListRefsProvider,
            Cache physicalInstanceSearchRowsCache,
            Cache mutualizedCodeListContentsCache,
            Executor cacheRefreshExecutor) {
        String defaultLang = colecticaConfiguration.langs().getFirst();
        this.defaultLang = defaultLang;
        ColecticaLabels labels = new ColecticaLabels(colecticaConfiguration.langs());
        ColecticaSetReader setReader = new ColecticaSetReader(instanceConfiguration, colecticaClient);
        ColecticaVersionDates versionDates = new ColecticaVersionDates(colecticaClient, instanceConfiguration);

        this.catalog = new ColecticaCatalogRepository(
                instanceConfiguration, colecticaClient, labels, ddi3ToDdi4Converter, cacheRefreshExecutor);
        this.searchRowsCache = new PhysicalInstanceSearchRowsCache(physicalInstanceSearchRowsCache, defaultLang);
        this.mutualizedCodeListContents = mutualizedCodeListContentsCache;
        this.physicalInstanceReader = new ColecticaPhysicalInstanceReader(
                instanceConfiguration, ddi3ToDdi4Converter, setReader, colecticaClient);
        this.groupReader = new ColecticaGroupSetReader(colecticaClient, defaultLang);
        this.itemByIdReader = new ColecticaItemByIdReader(colecticaClient, ddi3ToDdi4Converter);
        this.codeLists = new ColecticaCodeListRepository(
                instanceConfiguration,
                colecticaClient,
                ddi3ToDdi4Converter,
                setReader,
                versionDates,
                labels,
                mutualizedCodeListRefsProvider);
        this.hierarchy = new ColecticaHierarchyBrowser(instanceConfiguration, colecticaClient, catalog, codeLists);
        this.usages = new ColecticaUsageRepository(instanceConfiguration, colecticaClient, labels);
        this.studyUnitVariables = new ColecticaStudyUnitVariablesReader(
                instanceConfiguration, colecticaClient, ddi3ToDdi4Converter, labels);
        this.missingValues = new ColecticaMissingValuesRepository(colecticaClient, ddi3ToDdi4Converter, hierarchy);
        ColecticaSchemeFiler schemeFiler = new ColecticaSchemeFiler(
                instanceConfiguration,
                colecticaConfiguration,
                colecticaClient,
                ddi3ToDdi4Converter,
                ddi4ToDdi3Converter,
                mutualizedCodeListRefsProvider,
                catalog);
        this.physicalInstanceWriter = new ColecticaPhysicalInstanceWriter(
                instanceConfiguration,
                colecticaClient,
                ddi4ToDdi3Converter,
                physicalInstanceReader,
                schemeFiler,
                labels);
        this.itemCreator = new ColecticaItemCreator(colecticaClient, ddi4ToDdi3Converter);
    }

    // --- Catalogue -------------------------------------------------------------------------------

    @Override
    public List<PartialPhysicalInstance> getPhysicalInstances() {
        return catalog.getPhysicalInstances();
    }

    @Override
    public List<PartialPhysicalInstance> getPhysicalInstancesViaAdvancedQuery() {
        return catalog.getPhysicalInstancesViaAdvancedQuery();
    }

    /** Mémoïsé, invalidé à chaque écriture de PhysicalInstance. */
    @Override
    @Cacheable(ColecticaCacheNames.PHYSICAL_INSTANCE_SEARCH_ROWS)
    public List<PhysicalInstanceSearchRow> getPhysicalInstanceSearchRows() {
        return catalog.getPhysicalInstanceSearchRows();
    }

    /**
     * Vide la région {@link ColecticaCacheNames#PHYSICAL_INSTANCE_SEARCH_ROWS} pour que le prochain
     * {@link #getPhysicalInstanceSearchRows()} reparcoure Colectica. Les écritures de PhysicalInstance
     * l'évincent déjà ; ceci couvre les changements survenus hors de Bauhaus, qu'aucune écriture locale
     * ne signale. Les créateurs de séries ({@link ColecticaCacheNames#SERIES_CREATORS}) sont vidés en
     * même temps.
     */
    @Override
    @CacheEvict(
            cacheNames = {ColecticaCacheNames.PHYSICAL_INSTANCE_SEARCH_ROWS, ColecticaCacheNames.SERIES_CREATORS},
            allEntries = true)
    public void evictPhysicalInstanceSearchRowsCache() {
        logger.info("Physical instance search rows cache evicted");
    }

    @Override
    public List<PartialLogicalProduct> getLogicalProducts() {
        return catalog.getLogicalProducts();
    }

    @Override
    public List<PartialGroup> getGroups() {
        return catalog.getGroups();
    }

    @Override
    public List<PartialStudyUnit> getStudyUnits() {
        return catalog.getStudyUnits();
    }

    @Override
    public List<PartialCodeListScheme> getCodeListSchemes() {
        return catalog.getCodeListSchemes();
    }

    @Override
    public PhysicalInstanceParents getPhysicalInstanceParents(String agencyId, String id) {
        return catalog.getPhysicalInstanceParents(agencyId, id);
    }

    @Override
    public List<String> getGroupSeriesIris(String agencyId, String groupId) {
        return itemByIdReader.groupSeriesIris(agencyId, groupId);
    }

    @Override
    public Optional<String> getStudyUnitOperationIri(String agencyId, String studyUnitId) {
        return itemByIdReader.studyUnitOperationIri(agencyId, studyUnitId);
    }

    /**
     * Calcule le cache opération → StudyUnits, recalculé ensuite en tâche de fond à chaque création,
     * modification (PATCH, PUT) ou duplication de PhysicalInstance.
     */
    @Override
    public int refreshStudyUnitsByOperationCache() {
        return catalog.refreshStudyUnitsByOperation();
    }

    @Override
    public Optional<Ddi4StudyUnit> findStudyUnitMirroring(Collection<String> operationIris) {
        return catalog.findStudyUnitMirroring(operationIris);
    }

    @Override
    public Optional<Ddi4Group> findGroupMirroring(Collection<String> seriesIris) {
        return catalog.findGroupMirroring(seriesIris);
    }

    @Override
    public void invalidateGroupsBySeriesCache() {
        catalog.invalidateGroupsBySeries();
    }

    @Override
    public Optional<String> findStudyUnitXmlByOperationIri(String operationIri, @Nullable Instant modifiedSince) {
        return catalog.findStudyUnitXmlByOperationIri(operationIri, modifiedSince);
    }

    @Override
    public Optional<Ddi4StudyUnitResponse> findStudyUnitByOperationIri(
            String operationIri, @Nullable Instant modifiedSince) {
        return catalog.findStudyUnitByOperationIri(operationIri, modifiedSince);
    }

    @Override
    public List<PartialPhysicalInstance> findPhysicalInstancesByOperationIris(Collection<String> operationIris) {
        return catalog.findPhysicalInstancesByOperationIris(operationIris);
    }

    @Override
    public List<OperationStudyUnit> findStudyUnitsByOperationIris(Collection<String> operationIris) {
        return catalog.findStudyUnitsByOperationIris(operationIris);
    }

    @Override
    public String getItemXml(String agency, String id, String version) {
        return catalog.getItemXml(agency, id, version);
    }

    @Override
    public String getItemXml(String agency, String id) {
        return catalog.getItemXml(agency, id, null);
    }

    // --- PhysicalInstance ------------------------------------------------------------------------

    @Override
    public Ddi4Response getPhysicalInstance(String agencyId, String id) {
        if (!ColecticaIdentifiers.isIdentifier(id)) {
            return null;
        }
        return physicalInstanceReader.getPhysicalInstance(agencyId, id);
    }

    @Override
    public List<Ddi4CodeList> getPhysicalInstanceCodeLists(String agencyId, String id) {
        return physicalInstanceReader.getPhysicalInstanceCodeLists(agencyId, id);
    }

    @Override
    public Ddi4Response getStoredItems(Ddi4Response items) {
        return physicalInstanceReader.getStoredItems(items);
    }

    @Override
    public List<Reference> getLatestVersions(List<Reference> references) {
        return physicalInstanceReader.getLatestVersions(references);
    }

    @Override
    public Ddi4Response getDataRelationships(String agencyId, String id, String version) {
        return physicalInstanceReader.getDataRelationships(agencyId, id, version);
    }

    @Override
    public String getDataRelationshipsXml(String agencyId, String id, String version) {
        return physicalInstanceReader.getDataRelationshipsXml(agencyId, id, version);
    }

    @Override
    public Ddi4Response createPhysicalInstance(CreatePhysicalInstanceRequest request) {
        Ddi4Response created = physicalInstanceWriter.createPhysicalInstance(request);
        searchRowsCache.add(createdPhysicalInstance(created), request.studyUnitAgency(), request.studyUnitId());
        catalog.refreshStudyUnitsByOperationNow();
        return created;
    }

    @Override
    public Ddi4Response createPhysicalInstance(CreatePhysicalInstanceRequest request, PhysicalInstanceIds ids) {
        Ddi4Response created = physicalInstanceWriter.createPhysicalInstance(request, ids);
        searchRowsCache.add(createdPhysicalInstance(created), request.studyUnitAgency(), request.studyUnitId());
        catalog.refreshStudyUnitsByOperationNow();
        return created;
    }

    /**
     * Sans changement de rattachement, la ligne de recherche est mise à jour en place ; un rattachement
     * à une StudyUnit change les parents, la région est donc vidée.
     */
    @Override
    public void updatePhysicalInstance(String agencyId, String id, UpdatePhysicalInstanceRequest request) {
        Ddi4PhysicalInstance saved = physicalInstanceWriter.updatePhysicalInstance(agencyId, id, request);
        if (request.attachesToStudyUnit()) {
            searchRowsCache.clear();
        } else {
            searchRowsCache.refresh(agencyId, id, saved);
        }
        catalog.refreshStudyUnitsByOperationAsync();
    }

    /** La copie rejoint la recherche sous les parents déjà cachés de sa StudyUnit, sans relecture. */
    @Override
    public Reference duplicatePhysicalInstance(String agencyId, String id, DuplicatePhysicalInstanceRequest request) {
        Ddi4PhysicalInstance copy = physicalInstanceWriter.duplicatePhysicalInstance(agencyId, id, request);
        searchRowsCache.add(copy, request.studyUnitAgency(), request.studyUnitId());
        catalog.refreshStudyUnitsByOperationAsync();
        return Reference.of(copy.agency(), copy.id(), copy.version(), Ddi4PhysicalInstance.TYPE_NAME);
    }

    @Override
    @CacheEvict(cacheNames = ColecticaCacheNames.PHYSICAL_INSTANCE_SEARCH_ROWS, allEntries = true)
    public Reference reuseVariables(String agencyId, String id, ReuseVariablesRequest request) {
        return physicalInstanceWriter.reuseVariables(
                agencyId, id, request, catalog.getPhysicalInstanceParents(agencyId, id));
    }

    @Override
    @CacheEvict(cacheNames = ColecticaCacheNames.PHYSICAL_INSTANCE_SEARCH_ROWS, allEntries = true)
    public Reference rollover(Ddi4Response source, RolloverRequest request, Map<String, Reference> reusedBySourceId) {
        Reference created = physicalInstanceWriter.rollover(source, request, reusedBySourceId);
        catalog.refreshStudyUnitsByOperationAsync();
        return created;
    }

    /** Les parents ne changent pas : la ligne de recherche est mise à jour en place. */
    @Override
    public void updateFullPhysicalInstance(String agencyId, String id, Ddi4Response ddi4Response) {
        physicalInstanceWriter.updateFullPhysicalInstance(agencyId, id, ddi4Response);
        searchRowsCache.refresh(agencyId, id, savedPhysicalInstance(ddi4Response, id));
        catalog.refreshStudyUnitsByOperationAsync();
    }

    /** La PI relue après création ; {@code null} si la relecture n'a rien rendu. */
    private static Ddi4PhysicalInstance createdPhysicalInstance(Ddi4Response created) {
        if (created == null
                || created.physicalInstance() == null
                || created.physicalInstance().isEmpty()) {
            return null;
        }
        return created.physicalInstance().getFirst();
    }

    private static Ddi4PhysicalInstance savedPhysicalInstance(Ddi4Response ddi4Response, String id) {
        if (ddi4Response.physicalInstance() == null) {
            return null;
        }
        return ddi4Response.physicalInstance().stream()
                .filter(pi -> id.equals(pi.id()))
                .findFirst()
                .orElse(null);
    }

    // --- Group -----------------------------------------------------------------------------------

    @Override
    public Ddi4GroupResponse getGroup(String agencyId, String id) {
        if (!ColecticaIdentifiers.isIdentifier(id)) {
            return null;
        }
        try {
            return groupReader.getGroup(agencyId, id);
        } catch (HttpClientErrorException.NotFound _) {
            return null;
        }
    }

    @Override
    public Optional<Ddi4Group> findGroup(String agencyId, String id) {
        return itemByIdReader.findGroup(agencyId, id);
    }

    @Override
    public Optional<Ddi4LogicalProduct> findLogicalProduct(String agencyId, String id) {
        return itemByIdReader.findLogicalProduct(agencyId, id);
    }

    @Override
    public Optional<Ddi4CodeListScheme> findCodeListScheme(String agencyId, String id) {
        return itemByIdReader.findCodeListScheme(agencyId, id);
    }

    @Override
    public Optional<Ddi4CategoryScheme> findCategoryScheme(String agencyId, String id) {
        return itemByIdReader.findCategoryScheme(agencyId, id);
    }

    @Override
    public Optional<Ddi4ManagedRepresentationScheme> findManagedRepresentationScheme(String agencyId, String id) {
        return itemByIdReader.findManagedRepresentationScheme(agencyId, id);
    }

    @Override
    public Optional<Ddi4VariableScheme> findVariableScheme(String agencyId, String id) {
        return itemByIdReader.findVariableScheme(agencyId, id);
    }

    @Override
    public Optional<Ddi4StudyUnit> findStudyUnit(String agencyId, String id) {
        return itemByIdReader.findStudyUnit(agencyId, id);
    }

    // --- Listes de codes et navigation ------------------------------------------------------------

    /**
     * Contenu d'une liste de codes. L'endpoint est générique : le front y lit aussi les listes de
     * groupe, éditables, qui gardent la lecture complète ({@link ColecticaCodeListRepository#getCodeList}),
     * sans cache. Seules les listes mutualisées (lecture seule) passent par la lecture allégée, mise en
     * cache par {@code agence/id/version} : seul le numéro de la dernière version est demandé à
     * Colectica ({@code _getLatestVersionNumbers}, quasi gratuit) ; une nouvelle version change la clé.
     */
    @Override
    public Ddi4Response getMutualizedCodesList(String agencyId, String id) {
        if (!codeLists.isMutualized(agencyId, id)) {
            return codeLists.getCodeList(agencyId, id, null);
        }
        Integer version = codeLists.latestVersion(agencyId, id);
        if (version == null) {
            return null;
        }
        return mutualizedCodeListContents.get(
                agencyId + "/" + id + "/" + version, () -> codeLists.getMutualizedCodeList(agencyId, id, version));
    }

    /**
     * Vue allégée (valeur + libellé par code) d'une liste mutualisée, projetée depuis le même contenu
     * en cache que {@link #getMutualizedCodesList} ; {@code null} pour une liste non mutualisée ou
     * inconnue.
     */
    @Override
    public MutualizedCodeListCodes getMutualizedCodeListCodes(String agencyId, String id) {
        if (!codeLists.isMutualized(agencyId, id)) {
            return null;
        }
        Ddi4Response content = getMutualizedCodesList(agencyId, id);
        return content == null ? null : MutualizedCodeListCodes.from(content, defaultLang);
    }

    @Override
    public Ddi4Response getCodeList(String agencyId, String id, String version) {
        return codeLists.getCodeList(agencyId, id, version);
    }

    @Override
    public String getCodeListXml(String agencyId, String id, String version) {
        return codeLists.getCodeListXml(agencyId, id, version);
    }

    /**
     * Mis en cache ({@link ColecticaCacheNames#MUTUALIZED_CODES_LISTS}, TTL configuré par
     * {@code mutualized-codes-cache-ttl}) pour éviter d'interroger Colectica à chaque requête.
     */
    @Override
    @Cacheable(ColecticaCacheNames.MUTUALIZED_CODES_LISTS)
    public List<PartialCodesList> getMutualizedCodesLists() {
        return codeLists.getMutualizedCodesLists();
    }

    /**
     * Vide les deux caches mutualisés pour que le prochain {@link #getMutualizedCodesLists()} reparcoure
     * Colectica : les listes de codes de haut niveau ({@link ColecticaCacheNames#MUTUALIZED_CODES_LISTS})
     * et les références de CodeList du package sous-jacent
     * ({@link ColecticaCacheNames#MUTUALIZED_PACKAGE_CODE_LIST_REFS}, alimentées par
     * {@link MutualizedCodeListRefsProvider}). N'évincer que le premier servirait encore un arbre de
     * package périmé au recalcul : les deux régions sont donc purgées.
     */
    @Override
    @CacheEvict(
            cacheNames = {
                ColecticaCacheNames.MUTUALIZED_CODES_LISTS,
                ColecticaCacheNames.MUTUALIZED_PACKAGE_CODE_LIST_REFS
            },
            allEntries = true)
    public void evictMutualizedCodesListsCache() {
        logger.info("Mutualized codes lists caches evicted");
    }

    @Override
    @CacheEvict(
            cacheNames = {
                ColecticaCacheNames.MUTUALIZED_CODES_LISTS,
                ColecticaCacheNames.MUTUALIZED_PACKAGE_CODE_LIST_REFS,
                ColecticaCacheNames.PHYSICAL_INSTANCE_SEARCH_ROWS,
                ColecticaCacheNames.MUTUALIZED_CODE_LIST_CONTENTS,
                ColecticaCacheNames.SERIES_CREATORS
            },
            allEntries = true)
    public void evictAllCaches() {
        logger.info("All Colectica caches evicted");
    }

    @Override
    public List<PartialLogicalProduct> getLogicalProductsByGroup(String agencyId, String groupId) {
        return hierarchy.getLogicalProductsByGroup(agencyId, groupId);
    }

    @Override
    public List<PartialCodeListScheme> getCodeListSchemesByLogicalProduct(String agencyId, String logicalProductId) {
        return hierarchy.getCodeListSchemesByLogicalProduct(agencyId, logicalProductId);
    }

    @Override
    public List<PartialCodesList> getCodeListsByCodeListScheme(String agencyId, String codeListSchemeId) {
        return hierarchy.getCodeListsByCodeListScheme(agencyId, codeListSchemeId);
    }

    @Override
    public List<PartialCodesList> getCodeListsByGroup(String agencyId, String groupId) {
        return hierarchy.getCodeListsByGroup(agencyId, groupId);
    }

    @Override
    public List<PartialCodesList> getMissingCodesListsByGroup(String agencyId, String groupId) {
        return hierarchy.getMissingCodesListsByGroup(agencyId, groupId);
    }

    // --- Usages et valeurs sentinelles -------------------------------------------------------------

    @Override
    public List<CodeListVariableUsage> getVariablesUsingCodeList(String codeListAgencyId, String codeListId) {
        return usages.getVariablesUsingCodeList(codeListAgencyId, codeListId);
    }

    @Override
    public List<CategoryCodeListUsage> getCodeListsUsingCategory(String categoryAgencyId, String categoryId) {
        return usages.getCodeListsUsingCategory(categoryAgencyId, categoryId);
    }

    @Override
    public List<CodeListVariableUsage> getVariablesUsingMissingValuesRepresentation(String agencyId, String mmvrId) {
        return usages.getVariablesUsingMissingValuesRepresentation(agencyId, mmvrId);
    }

    // --- Réutilisation de variables ----------------------------------------------------------------

    @Override
    public Ddi4Response getStudyUnitVariables(String agencyId, String studyUnitId) {
        return studyUnitVariables.getStudyUnitVariables(agencyId, studyUnitId);
    }

    @Override
    public List<CodeListVariableUsage> getStudyUnitVariableUsages(String agencyId, String studyUnitId) {
        return studyUnitVariables.getStudyUnitVariableUsages(agencyId, studyUnitId);
    }

    @Override
    public List<PartialMissingValuesRepresentation> getMissingValuesRepresentationsByGroup(
            String agencyId, String groupId) {
        return missingValues.getMissingValuesRepresentationsByGroup(agencyId, groupId);
    }

    // --- Créations unitaires -----------------------------------------------------------------------

    @Override
    public void createLogicalProduct(Ddi4LogicalProduct logicalProduct) {
        itemCreator.createLogicalProduct(logicalProduct);
    }

    @Override
    public void createCodeListScheme(Ddi4CodeListScheme codeListScheme) {
        itemCreator.createCodeListScheme(codeListScheme);
    }

    @Override
    public void createCategoryScheme(Ddi4CategoryScheme categoryScheme) {
        itemCreator.createCategoryScheme(categoryScheme);
    }

    @Override
    public void createVariableScheme(Ddi4VariableScheme variableScheme) {
        itemCreator.createVariableScheme(variableScheme);
    }

    @Override
    public void createManagedRepresentationScheme(Ddi4ManagedRepresentationScheme managedRepresentationScheme) {
        itemCreator.createManagedRepresentationScheme(managedRepresentationScheme);
    }

    @Override
    public void createManagedMissingValuesRepresentation(
            Ddi4ManagedMissingValuesRepresentation managedMissingValuesRepresentation) {
        itemCreator.createManagedMissingValuesRepresentation(managedMissingValuesRepresentation);
    }

    @Override
    public void createCodeList(Ddi4CodeList codeList) {
        itemCreator.createCodeList(codeList);
    }

    @Override
    public void createCategory(Ddi4Category category) {
        itemCreator.createCategory(category);
    }
}
