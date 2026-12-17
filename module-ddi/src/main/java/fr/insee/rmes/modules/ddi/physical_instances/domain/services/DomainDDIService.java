package fr.insee.rmes.modules.ddi.physical_instances.domain.services;

import static fr.insee.rmes.domain.logging.LogSanitizer.forLog;

import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.DdiItemNotFoundException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.InvalidRolloverException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.InvalidSentinelValuesException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CategoryCodeListUsage;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Citation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CodeListVariableUsage;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CodeRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CogsDate;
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
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnitResponse;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Variable;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4VariableScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.DuplicatePhysicalInstanceRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangString;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.MutualizedCodeListCodes;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.OperationStudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialCodeListScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialCodesList;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialGroup;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialLogicalProduct;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialMissingValuesRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialPhysicalInstance;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceIds;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceParents;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceSearchRow;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.ReuseVariablesRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.RolloverRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.RolloverVariable;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.UpdatePhysicalInstanceRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.serverside.DDIRepository;
import fr.insee.rmes.modules.operation.operations.domain.port.serverside.OperationIrisPort;
import fr.insee.rmes.modules.operation.series.domain.port.serverside.SeriesCreatorsPort;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DomainDDIService implements DDIService {

    /** Fuseau des dates métier saisies sans heure (#1176). */
    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    static final Logger logger = LoggerFactory.getLogger(DomainDDIService.class);

    private final DDIRepository ddiRepository;
    private final SeriesCreatorsPort seriesCreatorsPort;
    private final OperationIrisPort operationIrisPort;
    private final Clock clock;

    private final boolean descriptionHidden;

    public DomainDDIService(
            DDIRepository ddiRepository,
            SeriesCreatorsPort seriesCreatorsPort,
            OperationIrisPort operationIrisPort,
            Clock clock,
            Set<String> hiddenPhysicalInstanceFields) {
        this.ddiRepository = ddiRepository;
        this.descriptionHidden = hiddenPhysicalInstanceFields.contains("description");
        this.seriesCreatorsPort = seriesCreatorsPort;
        this.operationIrisPort = operationIrisPort;
        this.clock = clock;
    }

    /**
     * Mêmes lignes mémoïsées que {@link #getPhysicalInstancesFilteredByStamp} : les deux listes restent
     * cohérentes après une écriture. Les PI orphelines (sans groupe) y figurent.
     */
    @Override
    public List<PartialPhysicalInstance> getPhysicalInstances() {
        logger.info("Starting to get physical instances list");
        return toPartialPhysicalInstances(searchPhysicalInstances());
    }

    @Override
    public List<PartialPhysicalInstance> getPhysicalInstancesFilteredByStamp(Set<String> userStamps) {
        logger.info("Starting to get physical instances filtered by stamp");
        return toPartialPhysicalInstances(searchPhysicalInstancesFilteredByStamp(userStamps));
    }

    private static List<PartialPhysicalInstance> toPartialPhysicalInstances(List<PhysicalInstanceSearchRow> rows) {
        return rows.stream()
                .map(row -> new PartialPhysicalInstance(
                        row.id(), row.label(), row.versionDate(), row.agency(), row.description()))
                .toList();
    }

    @Override
    public List<PhysicalInstanceSearchRow> searchPhysicalInstances() {
        logger.info("Starting advanced search of physical instances (joining study unit and group labels)");
        return ddiRepository.getPhysicalInstanceSearchRows().stream()
                .sorted(LabelComparators.byLabelAscending(PhysicalInstanceSearchRow::label))
                .toList();
    }

    /**
     * Lignes de la recherche avancée (mémoïsées, voir {@code getPhysicalInstanceSearchRows}) dont le
     * groupe parent est visible de l'utilisateur. Les groupes visibles sont calculés en une fois, comme
     * {@link #getGroupsFilteredByStamp} : aucune lecture par PI ni par groupe. Les PI orphelines
     * (sans groupe) sont écartées.
     */
    @Override
    public List<PhysicalInstanceSearchRow> searchPhysicalInstancesFilteredByStamp(Set<String> userStamps) {
        logger.info("Starting advanced search of physical instances filtered by stamp");
        Set<String> visibleGroupKeys = getGroupsFilteredByStamp(userStamps).stream()
                .map(group -> groupKey(group.agency(), group.id()))
                .collect(Collectors.toSet());
        return searchPhysicalInstances().stream()
                .filter(row -> row.groupId() != null)
                .filter(row -> visibleGroupKeys.contains(groupKey(row.groupAgency(), row.groupId())))
                .toList();
    }

    private static String groupKey(String agency, String id) {
        return agency + "|" + id;
    }

    @Override
    public List<PartialLogicalProduct> getLogicalProducts() {
        logger.info("Starting to get logical products list");
        return ddiRepository.getLogicalProducts();
    }

    @Override
    public List<PartialLogicalProduct> getLogicalProductsByGroup(String agencyId, String groupId) {
        if (logger.isInfoEnabled()) {
            logger.info("Starting to get logical products for group {}/{}", forLog(agencyId), forLog(groupId));
        }
        return ddiRepository.getLogicalProductsByGroup(agencyId, groupId);
    }

    @Override
    public List<PartialCodeListScheme> getCodeListSchemes() {
        logger.info("Starting to get code list schemes list");
        return ddiRepository.getCodeListSchemes();
    }

    @Override
    public List<PartialCodeListScheme> getCodeListSchemesByLogicalProduct(String agencyId, String logicalProductId) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Starting to get code list schemes for logical product {}/{}",
                    forLog(agencyId),
                    forLog(logicalProductId));
        }
        return ddiRepository.getCodeListSchemesByLogicalProduct(agencyId, logicalProductId);
    }

    @Override
    public List<PartialCodesList> getCodeListsByCodeListScheme(String agencyId, String codeListSchemeId) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Starting to get code lists for code list scheme {}/{}",
                    forLog(agencyId),
                    forLog(codeListSchemeId));
        }
        return ddiRepository.getCodeListsByCodeListScheme(agencyId, codeListSchemeId);
    }

    @Override
    public List<PartialCodesList> getCodeListsByGroup(String agencyId, String groupId) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Starting to get all code lists for group {}/{} (all logical products / code list schemes)",
                    forLog(agencyId),
                    forLog(groupId));
        }

        return ddiRepository.getCodeListsByGroup(agencyId, groupId);
    }

    @Override
    public List<PartialCodesList> getMissingCodesListsByGroup(String agencyId, String groupId) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Starting to get missing (sentinel) code lists for group {}/{}", forLog(agencyId), forLog(groupId));
        }
        return ddiRepository.getMissingCodesListsByGroup(agencyId, groupId);
    }

    @Override
    public List<PartialMissingValuesRepresentation> getMissingValuesRepresentationsByGroup(
            String agencyId, String groupId) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Starting to get reusable missing values representations for group {}/{}",
                    forLog(agencyId),
                    forLog(groupId));
        }
        return ddiRepository.getMissingValuesRepresentationsByGroup(agencyId, groupId);
    }

    @Override
    public List<CodeListVariableUsage> getVariablesUsingCodeList(String codeListAgencyId, String codeListId) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Starting to get variables using code list {}/{}", forLog(codeListAgencyId), forLog(codeListId));
        }
        return ddiRepository.getVariablesUsingCodeList(codeListAgencyId, codeListId);
    }

    @Override
    public List<CategoryCodeListUsage> getCodeListsUsingCategory(String categoryAgencyId, String categoryId) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Starting to get code lists using category {}/{}", forLog(categoryAgencyId), forLog(categoryId));
        }
        return ddiRepository.getCodeListsUsingCategory(categoryAgencyId, categoryId);
    }

    @Override
    public List<CodeListVariableUsage> getVariablesUsingMissingValuesRepresentation(String agencyId, String mmvrId) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Starting to get variables using missing values representation {}/{}",
                    forLog(agencyId),
                    forLog(mmvrId));
        }
        return ddiRepository.getVariablesUsingMissingValuesRepresentation(agencyId, mmvrId);
    }

    @Override
    public Ddi4Response getStudyUnitVariables(String agencyId, String studyUnitId) {
        if (logger.isInfoEnabled()) {
            logger.info("Starting to get variables of study unit {}/{}", forLog(agencyId), forLog(studyUnitId));
        }
        return ddiRepository.getStudyUnitVariables(agencyId, studyUnitId);
    }

    @Override
    public List<CodeListVariableUsage> getStudyUnitVariableUsages(String agencyId, String studyUnitId) {
        if (logger.isInfoEnabled()) {
            logger.info("Starting to get variable usages of study unit {}/{}", forLog(agencyId), forLog(studyUnitId));
        }
        return ddiRepository.getStudyUnitVariableUsages(agencyId, studyUnitId);
    }

    @Override
    public List<PartialGroup> getGroups() {
        logger.info("Starting to get groups list");
        return ddiRepository.getGroups().stream()
                .sorted(LabelComparators.byLabelAscending(PartialGroup::label))
                .toList();
    }

    @Override
    public List<PartialGroup> getGroupsFilteredByStamp(Set<String> userStamps) {
        logger.info("Starting to get groups filtered by stamp");
        List<PartialGroup> allGroups = ddiRepository.getGroups();

        Set<String> allSeriesIris =
                allGroups.stream().flatMap(g -> g.seriesIris().stream()).collect(Collectors.toSet());

        Map<String, List<String>> creatorsByIri = seriesCreatorsPort.getCreatorsForSeries(allSeriesIris);

        return allGroups.stream()
                .filter(group -> group.seriesIris().stream().anyMatch(iri -> {
                    List<String> creators = creatorsByIri.getOrDefault(iri, List.of());
                    return creators.stream().anyMatch(userStamps::contains);
                }))
                .sorted(LabelComparators.byLabelAscending(PartialGroup::label))
                .toList();
    }

    @Override
    public Ddi4GroupResponse getDdi4Group(String agencyId, String id) {
        Ddi4GroupResponse response = ddiRepository.getGroup(agencyId, id);
        if (response == null) {
            throw DdiItemNotFoundException.group(agencyId, id);
        }
        if (response.studyUnit() == null) {
            return response;
        }
        List<Ddi4StudyUnit> sortedStudyUnits = response.studyUnit().stream()
                .sorted(LabelComparators.byLabelDescending(DomainDDIService::studyUnitLabel))
                .toList();
        return new Ddi4GroupResponse(
                response.schema(), response.topLevelReference(), response.group(), sortedStudyUnits);
    }

    private static String studyUnitLabel(Ddi4StudyUnit studyUnit) {
        Citation citation = studyUnit.citation();
        if (citation == null || citation.title() == null || citation.title().isEmpty()) {
            return "";
        }
        return citation.title().getFirst().value();
    }

    @Override
    public Ddi4Response getDdi4PhysicalInstance(String agencyId, String id) {
        Ddi4Response response = this.ddiRepository.getPhysicalInstance(agencyId, id);
        if (response == null) {
            throw DdiItemNotFoundException.physicalInstance(agencyId, id);
        }
        if (response.variable() == null) {
            return response;
        }
        // Tri par défaut des variables sur le nom (VariableName), ascendant.
        List<Ddi4Variable> sortedVariables = response.variable().stream()
                .sorted(LabelComparators.byLabelAscending(DomainDDIService::variableName))
                .toList();
        return new Ddi4Response(
                response.schema(),
                response.topLevelReference(),
                response.physicalInstance(),
                response.dataRelationship(),
                sortedVariables,
                response.codeList(),
                response.category(),
                response.managedMissingValuesRepresentation());
    }

    private static String variableName(Ddi4Variable variable) {
        List<LangString> names = variable.variableName();
        if (names == null || names.isEmpty()) {
            return "";
        }
        return names.getFirst().value();
    }

    @Override
    public List<Ddi4CodeList> getPhysicalInstanceCodeLists(String agencyId, String id) {
        return ddiRepository.getPhysicalInstanceCodeLists(agencyId, id);
    }

    @Override
    public Ddi4Response updatePhysicalInstance(String agencyId, String id, UpdatePhysicalInstanceRequest request) {
        ddiRepository.updatePhysicalInstance(agencyId, id, withoutHiddenFields(request));
        return ddiRepository.getPhysicalInstance(agencyId, id);
    }

    @Override
    public Ddi4Response duplicatePhysicalInstance(
            String agencyId, String id, DuplicatePhysicalInstanceRequest request) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Duplicating physical instance {}/{} with label: {}",
                    forLog(agencyId),
                    forLog(id),
                    forLog(request.physicalInstanceLabel()));
        }
        Reference copy = ddiRepository.duplicatePhysicalInstance(agencyId, id, request);
        return ddiRepository.getPhysicalInstance(copy.agency(), copy.id());
    }

    @Override
    public Ddi4Response reuseVariables(String agencyId, String id, ReuseVariablesRequest request) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Creating a physical instance reusing {} variables of {}/{}",
                    request.variableIds().size(),
                    forLog(agencyId),
                    forLog(id));
        }
        Reference created = ddiRepository.reuseVariables(agencyId, id, request);
        return ddiRepository.getPhysicalInstance(created.agency(), created.id());
    }

    @Override
    public Ddi4Response rollover(String agencyId, String id, RolloverRequest request) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Rolling physical instance {}/{} over to study unit {}/{} with {} variables",
                    forLog(agencyId),
                    forLog(id),
                    forLog(request.studyUnitAgency()),
                    forLog(request.studyUnitId()),
                    request.variables().size());
        }
        PhysicalInstanceParents parents = ddiRepository.getPhysicalInstanceParents(agencyId, id);
        checkRolloverTarget(parents, request);

        Ddi4Response source = ddiRepository.getPhysicalInstance(agencyId, id);
        if (source == null) {
            throw DdiItemNotFoundException.physicalInstance(agencyId, id);
        }
        Set<String> sourceIds = Optional.ofNullable(source.variable()).orElse(List.of()).stream()
                .map(Ddi4Variable::id)
                .collect(Collectors.toSet());
        List<String> unknownIds = request.variables().stream()
                .map(RolloverVariable::sourceId)
                .filter(sourceId -> !sourceIds.contains(sourceId))
                .toList();
        if (!unknownIds.isEmpty()) {
            throw InvalidRolloverException.notInSource(unknownIds);
        }

        Map<String, Reference> reusedBySourceId = resolveReusedVariables(request);
        Reference created = ddiRepository.rollover(source, request, reusedBySourceId);
        return ddiRepository.getPhysicalInstance(created.agency(), created.id());
    }

    /**
     * La cible d'une nouvelle période est une autre étude du groupe de la source : le groupe de la
     * requête, qui porte le contrôle du droit CREATE, doit être le sien.
     */
    private void checkRolloverTarget(PhysicalInstanceParents parents, RolloverRequest request) {
        if (!parents.groupAgency().equals(request.groupAgency())
                || !parents.groupId().equals(request.groupId())) {
            throw InvalidRolloverException.groupMismatch(request.groupAgency(), request.groupId());
        }
        if (parents.studyUnitAgency().equals(request.studyUnitAgency())
                && parents.studyUnitId().equals(request.studyUnitId())) {
            throw InvalidRolloverException.sameStudyUnit(request.studyUnitAgency(), request.studyUnitId());
        }
        boolean classifiedByGroup = ddiRepository
                .findGroup(parents.groupAgency(), parents.groupId())
                .map(Ddi4Group::studyUnitReference)
                .orElse(List.of())
                .stream()
                .anyMatch(ref -> request.studyUnitAgency().equals(ref.agency())
                        && request.studyUnitId().equals(ref.id()));
        if (!classifiedByGroup) {
            throw InvalidRolloverException.studyUnitNotInGroup(request.studyUnitAgency(), request.studyUnitId());
        }
    }

    /**
     * Variables de l'étude cible qui remplacent une variable source. Chacune doit être rangée dans le
     * VariableScheme de l'étude cible et pointer directement sur la variable source par son
     * {@code BasedOn} : l'ascendance n'est pas remontée.
     */
    private Map<String, Reference> resolveReusedVariables(RolloverRequest request) {
        List<RolloverVariable> reused =
                request.variables().stream().filter(RolloverVariable::reuses).toList();
        if (reused.isEmpty()) {
            return Map.of();
        }
        List<Ddi4Variable> targetVariables = Optional.ofNullable(ddiRepository
                        .getStudyUnitVariables(request.studyUnitAgency(), request.studyUnitId())
                        .variable())
                .orElse(List.of());
        Map<String, Reference> reusedBySourceId = new HashMap<>();
        List<String> invalid = new ArrayList<>();
        for (RolloverVariable variable : reused) {
            Optional<Ddi4Variable> target = targetVariables.stream()
                    .filter(candidate -> candidate.agency().equals(variable.reusedAgency())
                            && candidate.id().equals(variable.reusedId()))
                    .filter(candidate -> directlyBasedOn(candidate, variable.sourceId()))
                    .findFirst();
            if (target.isPresent()) {
                Ddi4Variable found = target.get();
                reusedBySourceId.put(
                        variable.sourceId(),
                        Reference.of(found.agency(), found.id(), found.version(), Ddi4Variable.TYPE_NAME));
            } else {
                invalid.add(variable.sourceId());
            }
        }
        if (!invalid.isEmpty()) {
            throw InvalidRolloverException.invalidReuse(invalid);
        }
        return reusedBySourceId;
    }

    private static boolean directlyBasedOn(Ddi4Variable variable, String sourceId) {
        return variable.basedOnObject() != null
                && variable.basedOnObject().basedOnReferences() != null
                && variable.basedOnObject().basedOnReferences().stream().anyMatch(ref -> sourceId.equals(ref.id()));
    }

    @Override
    public void updateFullPhysicalInstance(String agencyId, String id, Ddi4Response ddi4Response) {
        validateSentinelValues(ddi4Response);
        UniquenessValidator.validate(ddi4Response);
        // Lecture préalable de l'état stocké : les items non modifiés gardent leur date stockée, les
        // items modifiés ou nouveaux passent à « maintenant », avec propagation enfant → parent.
        // Seuls les items du payload sont relus (listes de codes et catégories comprises, sans quoi
        // elles passeraient pour nouvelles), et des items qu'il référence seulement, rien que la
        // version : relire le set complet de la PI coûtait des dizaines de secondes.
        Ddi4Response current = ddiRepository.getStoredItems(ddi4Response);
        List<Reference> referenced = ddiRepository.getLatestVersions(StoredVersions.references(ddi4Response));
        // Versions alignées sur l'état stocké avant la comparaison des contenus : la v1 émise par le
        // front ferait sinon passer chaque item en v2+ pour modifié.
        Ddi4Response reconciled = VersionDateReconciler.reconcile(
                current,
                StoredVersions.align(current, referenced, ddi4Response),
                CogsDate.ofDateTime(ZonedDateTime.now(clock).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)));
        ddiRepository.updateFullPhysicalInstance(agencyId, id, reconciled);
    }

    /**
     * Valeurs sentinelles (#1566) : la carte rend les labels obligatoires sur la MMVR et sur sa
     * CodeList de sentinelles — un payload qui les omet est rejeté avant toute écriture.
     */
    private static void validateSentinelValues(Ddi4Response ddi4Response) {
        List<Ddi4ManagedMissingValuesRepresentation> mmvrs = ddi4Response.managedMissingValuesRepresentation();
        if (mmvrs == null) {
            return;
        }
        Map<String, Ddi4CodeList> codeListsByKey = new HashMap<>();
        for (Ddi4CodeList codeList :
                ddi4Response.codeList() != null ? ddi4Response.codeList() : List.<Ddi4CodeList>of()) {
            codeListsByKey.put(codeList.agency() + "/" + codeList.id(), codeList);
        }
        for (Ddi4ManagedMissingValuesRepresentation mmvr : mmvrs) {
            if (hasNoLabel(mmvr.label())) {
                throw InvalidSentinelValuesException.missingRepresentationLabel(mmvr.agency(), mmvr.id());
            }
            for (CodeRepresentation rep : mmvr.missingCodeRepresentation() != null
                    ? mmvr.missingCodeRepresentation()
                    : List.<CodeRepresentation>of()) {
                Reference codeListRef = rep.codeListReference();
                if (codeListRef == null) {
                    continue;
                }
                Ddi4CodeList sentinelCodeList = codeListsByKey.get(codeListRef.agency() + "/" + codeListRef.id());
                if (sentinelCodeList != null && hasNoLabel(sentinelCodeList.label())) {
                    throw InvalidSentinelValuesException.missingCodeListLabel(
                            sentinelCodeList.agency(), sentinelCodeList.id());
                }
            }
        }
    }

    private static boolean hasNoLabel(List<LangString> label) {
        return label == null
                || label.stream()
                        .noneMatch(
                                entry -> entry.value() != null && !entry.value().isBlank());
    }

    @Override
    public Ddi4Response createPhysicalInstance(CreatePhysicalInstanceRequest request) {
        if (logger.isInfoEnabled()) {
            logger.info("Creating new physical instance with label: {}", forLog(request.physicalInstanceLabel()));
        }
        return ddiRepository.createPhysicalInstance(withoutHiddenFields(request));
    }

    private CreatePhysicalInstanceRequest withoutHiddenFields(CreatePhysicalInstanceRequest request) {
        if (!descriptionHidden) return request;
        return new CreatePhysicalInstanceRequest(
                request.physicalInstanceLabel(),
                request.dataRelationshipLabel(),
                request.logicalRecordLabel(),
                request.studyUnitId(),
                request.studyUnitAgency(),
                request.groupId(),
                request.groupAgency(),
                null);
    }

    private UpdatePhysicalInstanceRequest withoutHiddenFields(UpdatePhysicalInstanceRequest request) {
        if (!descriptionHidden) return request;
        return new UpdatePhysicalInstanceRequest(
                request.physicalInstanceLabel(),
                request.dataRelationshipLabel(),
                request.logicalRecordLabel(),
                request.studyUnitId(),
                request.studyUnitAgency(),
                request.groupId(),
                request.groupAgency(),
                null);
    }

    @Override
    public Ddi4Response createPhysicalInstance(CreatePhysicalInstanceRequest request, PhysicalInstanceIds ids) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Creating new physical instance with label: {} and imposed id: {}",
                    forLog(request.physicalInstanceLabel()),
                    forLog(ids.physicalInstance()));
        }
        return ddiRepository.createPhysicalInstance(request, ids);
    }

    @Override
    public Optional<Ddi4LogicalProduct> findLogicalProduct(String agencyId, String id) {
        return ddiRepository.findLogicalProduct(agencyId, id);
    }

    @Override
    public Optional<Ddi4CodeListScheme> findCodeListScheme(String agencyId, String id) {
        return ddiRepository.findCodeListScheme(agencyId, id);
    }

    @Override
    public Optional<Ddi4CategoryScheme> findCategoryScheme(String agencyId, String id) {
        return ddiRepository.findCategoryScheme(agencyId, id);
    }

    @Override
    public Optional<Ddi4ManagedRepresentationScheme> findManagedRepresentationScheme(String agencyId, String id) {
        return ddiRepository.findManagedRepresentationScheme(agencyId, id);
    }

    @Override
    public Optional<Ddi4VariableScheme> findVariableScheme(String agencyId, String id) {
        return ddiRepository.findVariableScheme(agencyId, id);
    }

    @Override
    public void createLogicalProduct(Ddi4LogicalProduct logicalProduct) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Creating logical product: {}/{}", forLog(logicalProduct.agency()), forLog(logicalProduct.id()));
        }
        ddiRepository.createLogicalProduct(logicalProduct);
    }

    @Override
    public void createCodeListScheme(Ddi4CodeListScheme codeListScheme) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Creating code list scheme: {}/{}", forLog(codeListScheme.agency()), forLog(codeListScheme.id()));
        }
        ddiRepository.createCodeListScheme(codeListScheme);
    }

    @Override
    public void createCategoryScheme(Ddi4CategoryScheme categoryScheme) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Creating category scheme: {}/{}", forLog(categoryScheme.agency()), forLog(categoryScheme.id()));
        }
        ddiRepository.createCategoryScheme(categoryScheme);
    }

    @Override
    public void createVariableScheme(Ddi4VariableScheme variableScheme) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Creating variable scheme: {}/{}", forLog(variableScheme.agency()), forLog(variableScheme.id()));
        }
        ddiRepository.createVariableScheme(variableScheme);
    }

    @Override
    public void createManagedRepresentationScheme(Ddi4ManagedRepresentationScheme managedRepresentationScheme) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Creating managed representation scheme: {}/{}",
                    forLog(managedRepresentationScheme.agency()),
                    forLog(managedRepresentationScheme.id()));
        }
        ddiRepository.createManagedRepresentationScheme(managedRepresentationScheme);
    }

    @Override
    public void createManagedMissingValuesRepresentation(
            Ddi4ManagedMissingValuesRepresentation managedMissingValuesRepresentation) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Creating managed missing values representation: {}/{}",
                    forLog(managedMissingValuesRepresentation.agency()),
                    forLog(managedMissingValuesRepresentation.id()));
        }
        ddiRepository.createManagedMissingValuesRepresentation(managedMissingValuesRepresentation);
    }

    @Override
    public void createCodeList(Ddi4CodeList codeList) {
        if (logger.isInfoEnabled()) {
            logger.info("Creating code list: {}/{}", forLog(codeList.agency()), forLog(codeList.id()));
        }
        ddiRepository.createCodeList(codeList);
    }

    @Override
    public void createCategory(Ddi4Category category) {
        if (logger.isInfoEnabled()) {
            logger.info("Creating category: {}/{}", forLog(category.agency()), forLog(category.id()));
        }
        ddiRepository.createCategory(category);
    }

    @Override
    public List<PartialCodesList> getMutualizedCodesLists() {
        logger.info("Starting to get mutualized codes lists");
        return ddiRepository.getMutualizedCodesLists();
    }

    @Override
    public void evictMutualizedCodesListsCache() {
        logger.info("Evicting mutualized codes lists cache");
        ddiRepository.evictMutualizedCodesListsCache();
    }

    @Override
    public void evictPhysicalInstanceSearchRowsCache() {
        logger.info("Evicting physical instance search rows cache");
        ddiRepository.evictPhysicalInstanceSearchRowsCache();
    }

    @Override
    public void evictAllCaches() {
        logger.info("Evicting all Colectica caches");
        ddiRepository.evictAllCaches();
    }

    @Override
    public MutualizedCodeListCodes getMutualizedCodeListCodes(String agencyId, String id) {
        if (logger.isInfoEnabled()) {
            logger.info("Getting codes of mutualized codes list {}/{}", forLog(agencyId), forLog(id));
        }
        return ddiRepository.getMutualizedCodeListCodes(agencyId, id);
    }

    @Override
    public Ddi4Response getMutualizedCodesList(String agencyId, String id) {
        if (logger.isInfoEnabled()) {
            logger.info("Getting mutualized codes list {}/{}", forLog(agencyId), forLog(id));
        }
        return ddiRepository.getMutualizedCodesList(agencyId, id);
    }

    @Override
    public Ddi4Response getCodeList(String agencyId, String id, String version) {
        if (logger.isInfoEnabled()) {
            logger.info("Getting code list {}/{}/{}", forLog(agencyId), forLog(id), forLog(version));
        }
        return ddiRepository.getCodeList(agencyId, id, version);
    }

    @Override
    public String getCodeListXml(String agencyId, String id, String version) {
        if (logger.isInfoEnabled()) {
            logger.info("Getting code list DDI 3.3 XML {}/{}/{}", forLog(agencyId), forLog(id), forLog(version));
        }
        return ddiRepository.getCodeListXml(agencyId, id, version);
    }

    @Override
    public Ddi4Response getDataRelationships(String agencyId, String id, String version) {
        if (logger.isInfoEnabled()) {
            logger.info("Getting data relationships {}/{}/{}", forLog(agencyId), forLog(id), forLog(version));
        }
        return ddiRepository.getDataRelationships(agencyId, id, version);
    }

    @Override
    public String getDataRelationshipsXml(String agencyId, String id, String version) {
        if (logger.isInfoEnabled()) {
            logger.info(
                    "Getting data relationships DDI 3.3 XML {}/{}/{}", forLog(agencyId), forLog(id), forLog(version));
        }
        return ddiRepository.getDataRelationshipsXml(agencyId, id, version);
    }

    @Override
    public String getItemXml(String agency, String id, String version) {
        if (logger.isInfoEnabled()) {
            logger.info("Getting DDI 3.3 XML for {}/{}/{}", forLog(agency), forLog(id), forLog(version));
        }
        return ddiRepository.getItemXml(agency, id, version);
    }

    @Override
    public String getItemXml(String agency, String id) {
        if (logger.isInfoEnabled()) {
            logger.info("Getting DDI 3.3 XML (latest version) for {}/{}", forLog(agency), forLog(id));
        }
        return ddiRepository.getItemXml(agency, id);
    }

    @Override
    public PhysicalInstanceParents getPhysicalInstanceParents(String agencyId, String id) {
        if (logger.isInfoEnabled()) {
            logger.info("Getting parents for physical instance {}/{}", forLog(agencyId), forLog(id));
        }
        // Les libellés (groupe, étude) arrivent avec la remontée des relations ; les stamps
        // créateurs et la série reflétée demandent de lire le groupe, et encore : ses seules IRIs
        // de séries. L'opération reflétée se lit de même sur la seule étude.
        PhysicalInstanceParents parents = ddiRepository.getPhysicalInstanceParents(agencyId, id);
        List<String> seriesIris = ddiRepository.getGroupSeriesIris(parents.groupAgency(), parents.groupId());
        String operationIri = ddiRepository
                .getStudyUnitOperationIri(parents.studyUnitAgency(), parents.studyUnitId())
                .orElse(null);
        return parents.resolved(
                creatorStampsOfSeries(seriesIris), seriesIris.isEmpty() ? null : seriesIris.getFirst(), operationIri);
    }

    /** Stamps créateurs (distincts) des séries données, via GraphDB ; vide sans série. */
    private List<String> creatorStampsOfSeries(List<String> seriesIris) {
        List<String> distinctSeriesIris = seriesIris.stream().distinct().toList();
        if (distinctSeriesIris.isEmpty()) {
            return List.of();
        }
        return seriesCreatorsPort.getCreatorsForSeries(distinctSeriesIris).values().stream()
                .flatMap(Collection::stream)
                .distinct()
                .toList();
    }

    @Override
    public Optional<String> getStudyUnitXmlByOperationIri(String operationIri, @Nullable LocalDate modifiedSince) {
        if (logger.isInfoEnabled()) {
            logger.info("Getting StudyUnit XML by operationIri: {}", forLog(operationIri));
        }
        return ddiRepository.findStudyUnitXmlByOperationIri(operationIri, startOfDayInParis(modifiedSince));
    }

    @Override
    public Optional<Ddi4StudyUnitResponse> getStudyUnitByOperationIri(
            String operationIri, @Nullable LocalDate modifiedSince) {
        if (logger.isInfoEnabled()) {
            logger.info("Getting StudyUnit DDI4 by operationIri: {}", forLog(operationIri));
        }
        return ddiRepository.findStudyUnitByOperationIri(operationIri, startOfDayInParis(modifiedSince));
    }

    /** Une date de mise à jour {@code AAAA-MM-JJ} s'entend à 0:00:00, heure de Paris (#1176). */
    private static @Nullable Instant startOfDayInParis(@Nullable LocalDate date) {
        return date == null ? null : date.atStartOfDay(PARIS).toInstant();
    }

    @Override
    public List<PartialPhysicalInstance> getPhysicalInstancesByOperation(String operationId) {
        if (logger.isInfoEnabled()) {
            logger.info("Getting physical instances by operation: {}", forLog(operationId));
        }
        return ddiRepository.findPhysicalInstancesByOperationIris(operationIrisPort.irisOf(operationId));
    }

    @Override
    public List<OperationStudyUnit> getStudyUnitsByOperation(String operationId) {
        if (logger.isInfoEnabled()) {
            logger.info("Getting study units by operation: {}", forLog(operationId));
        }
        return ddiRepository.findStudyUnitsByOperationIris(operationIrisPort.irisOf(operationId));
    }
}
