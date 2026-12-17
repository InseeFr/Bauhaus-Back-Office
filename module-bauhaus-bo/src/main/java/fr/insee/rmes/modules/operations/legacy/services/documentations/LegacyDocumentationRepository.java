package fr.insee.rmes.modules.operations.legacy.services.documentations;

import static fr.insee.rmes.domain.logging.LogSanitizer.forLog;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.Constants;
import fr.insee.rmes.DocumentationsProperties;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.ErrorCodes;
import fr.insee.rmes.exceptions.RmesBadRequestException;
import fr.insee.rmes.exceptions.RmesNotFoundException;
import fr.insee.rmes.graphdb.ObjectType;
import fr.insee.rmes.graphdb.ontologies.ADMS;
import fr.insee.rmes.graphdb.ontologies.INSEE;
import fr.insee.rmes.graphdb.ontologies.SDMX_MM;
import fr.insee.rmes.json.JSONUtils;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.operations.legacy.model.documentations.Documentation;
import fr.insee.rmes.modules.operations.legacy.model.documentations.DocumentationRubric;
import fr.insee.rmes.modules.operations.legacy.model.documentations.MAS;
import fr.insee.rmes.modules.operations.legacy.model.documentations.MSD;
import fr.insee.rmes.modules.operations.legacy.services.OperationsParentRepository;
import fr.insee.rmes.modules.operations.msd.infrastructure.graphdb.DocumentationQueries;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.DateUtils;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.vocabulary.DCTERMS;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.RDFS;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class LegacyDocumentationRepository {

    static final Logger logger = LoggerFactory.getLogger(LegacyDocumentationRepository.class);

    private final RepositoryGestion repoGestion;
    private final RepositoryPublication repositoryPublication;
    private final BauhausLanguagesProperties languages;
    private final DocumentationsProperties documentations;
    private final DocumentationRubricsRepository documentationRubricsRepository;
    private final DocumentationPublication documentationPublication;
    private final OperationsParentRepository operationsParentRepository;
    private final DocumentationQueries documentationQueries;

    private final BauhausIriFactory iriFactory;

    public LegacyDocumentationRepository(
            RepositoryGestion repoGestion,
            RepositoryPublication repositoryPublication,
            BauhausLanguagesProperties languages,
            DocumentationsProperties documentations,
            DocumentationRubricsRepository documentationRubricsRepository,
            DocumentationPublication documentationPublication,
            OperationsParentRepository operationsParentRepository,
            DocumentationQueries documentationQueries,
            BauhausIriFactory iriFactory) {
        this.iriFactory = iriFactory;
        this.repoGestion = repoGestion;
        this.repositoryPublication = repositoryPublication;
        this.languages = languages;
        this.documentations = documentations;
        this.documentationRubricsRepository = documentationRubricsRepository;
        this.documentationPublication = documentationPublication;
        this.operationsParentRepository = operationsParentRepository;
        this.documentationQueries = documentationQueries;
    }

    /**
     * GETTER
     * @param idSims
     * @return
     * @throws RmesException
     */
    /** Titre du SIMS, ou 404 s'il n'existe pas : seule sonde d'existence d'un rapport de métadonnées. */
    private JSONObject getExistingDocumentationTitle(String idSims) throws RmesException {
        JSONObject doc = repoGestion.getResponseAsObject(documentationQueries.getDocumentationTitleQuery(idSims));
        if (doc.isEmpty()) {
            throw new RmesNotFoundException(ErrorCodes.SIMS_UNKNOWN_ID, "Documentation not found", idSims);
        }
        return doc;
    }

    public JSONObject getDocumentationByIdSims(String idSims) throws RmesException {

        // Get general informations
        JSONObject doc = getExistingDocumentationTitle(idSims);
        doc.put(Constants.ID, idSims);

        // Get all rubrics
        documentationRubricsRepository.getAllRubricsJson(idSims, doc);
        return doc;
    }

    public Documentation getFullSimsForXml(String id) throws RmesException {
        return buildDocumentationFromJson(getDocumentationByIdSims(id), true);
    }

    public JSONObject getFullSimsForJson(String id) throws RmesException {
        return getDocumentationByIdSims(id);
    }

    /**
     * Java Object	Builder
     * @param jsonSims
     * @return Sims
     * @throws RmesException
     */
    public Documentation buildDocumentationFromJson(JSONObject jsonSims, Boolean forXml) throws RmesException {

        Documentation sims = new Documentation();
        String idSims = jsonSims.getString(Constants.ID);
        sims.setId(idSims);
        sims.setLabelLg1(jsonSims.getString(Constants.LABEL_LG1));
        sims.setLabelLg2(jsonSims.getString(Constants.LABEL_LG2));

        String[] target = operationsParentRepository.getDocumentationTargetTypeAndId(idSims);
        String targetType = target[0];
        String idDatabase = target[1];

        switch (targetType) {
            case Constants.OPERATION_UP:
                sims.setIdOperation(idDatabase);
                break;
            case Constants.SERIES_UP:
                sims.setIdSeries(idDatabase);
                break;
            case Constants.INDICATOR_UP:
                sims.setIdIndicator(idDatabase);
                break;
            default:
                break;
        }

        List<DocumentationRubric> rubrics = new ArrayList<>();

        if (jsonSims.has("rubrics")) {
            JSONArray docRubrics = jsonSims.getJSONArray("rubrics");

            JSONUtils.stream(docRubrics)
                    .map(rubric -> documentationRubricsRepository.buildRubricFromJson(rubric, forXml))
                    .forEach(rubrics::add);
            sims.setRubrics(rubrics);
        }
        return sims;
    }

    /**
     * CREATE or UPDATE
     * @param id, sims
     * @return
     * @throws RmesException
     */
    public String setMetadataReport(String id, Documentation sims, boolean create) throws RmesException {
        // Check idOperation/idSerie/IdIndicator and Init or check id sims
        String idTarget = sims.getIdTarget();
        if (create) {
            id = checkTargetHasNoSimsAndcreateSimsId(idTarget);
            sims.setId(id);
        } else {
            checkIdsBeforeUpdate(id, sims.getId(), idTarget);
        }
        IRI targetUri = getTarget(sims);

        String status = getDocumentationValidationStatus(id);

        if (create) {
            sims.setCreated(DateUtils.getCurrentDate());
            sims.setUpdated(DateUtils.getCurrentDate());
            AutoUpdatedDateRubrics.applyDate(sims.getRubrics(), getAutoUpdatedAttributeIds(), sims.getUpdated());
            saveRdfMetadataReport(sims, targetUri, ValidationStatus.UNPUBLISHED);
        } else {
            sims.setUpdated(DateUtils.getCurrentDate());
            AutoUpdatedDateRubrics.applyDate(sims.getRubrics(), getAutoUpdatedAttributeIds(), sims.getUpdated());
            if (status.equals(ValidationStatus.UNPUBLISHED.getValue()) || status.equals(Constants.UNDEFINED)) {
                saveRdfMetadataReport(sims, targetUri, ValidationStatus.UNPUBLISHED);
            } else {
                saveRdfMetadataReport(sims, targetUri, ValidationStatus.MODIFIED);
            }
        }

        logger.info("Create or update sims : {} - {}", forLog(sims.getId()), forLog(sims.getLabelLg1()));
        return sims.getId();
    }

    private Set<String> getAutoUpdatedAttributeIds() throws RmesException {
        JSONArray attributes = repoGestion.getResponseAsArray(documentationQueries.getAttributesQuery());
        Set<String> ids = new HashSet<>();
        JSONUtils.stream(attributes).forEach(attribute -> {
            if (AutoUpdatedDateRubrics.DCTERMS_MODIFIED.equals(attribute.optString("subPropertyOf", null))) {
                String id = attribute.optString(Constants.ID, null);
                if (id != null) ids.add(id.toUpperCase());
            }
        });
        return ids;
    }

    private String getDocumentationValidationStatus(String id) throws RmesException {
        try {
            return repoGestion
                    .getResponseAsObject(documentationQueries.getPublicationState(id))
                    .getString("state");
        } catch (JSONException _) {
            return Constants.UNDEFINED;
        }
    }

    /**
     * PUBLISH
     * @param id
     * @return
     * @throws RmesException
     */
    public void publishMetadataReport(String id) throws RmesException {

        // Find target
        String[] target = operationsParentRepository.getDocumentationTargetTypeAndId(id);
        String targetId = target[1];

        if (targetId.isEmpty()) {
            throw new RmesNotFoundException(ErrorCodes.SIMS_UNKNOWN_TARGET, "target not found for this Sims", id);
        }

        ResourcePublisher.rejectIfAlreadyPublished("MetadataReport", id, getDocumentationValidationStatus(id));

        /* Check if the target is already published - otherwise an unauthorizedException is thrown. */
        String status = operationsParentRepository.getValidationStatus(targetId);
        if (ResourcePublisher.isUnublished(status)) {
            throw new RmesBadRequestException(
                    ErrorCodes.OPERATION_VALIDATION_UNPUBLISHED_PARENT,
                    "This metadataReport cannot be published before its target is published. ",
                    new JSONObject().put("id", targetId));
        }

        documentationPublication.publishSims(id);

        Model model = new LinkedHashModel();
        Resource graph = iriFactory.simsGraph(id);
        IRI simsURI = iriFactory.objectIri(ObjectType.DOCUMENTATION, id);
        model.add(simsURI, INSEE.VALIDATION_STATE, RdfTriples.string(ValidationStatus.VALIDATED), graph);
        model.remove(simsURI, INSEE.VALIDATION_STATE, RdfTriples.string(ValidationStatus.UNPUBLISHED), graph);
        model.remove(simsURI, INSEE.VALIDATION_STATE, RdfTriples.string(ValidationStatus.MODIFIED), graph);
        logger.info("Validate sims : {}", simsURI);

        repoGestion.objectValidation(simsURI, model);
    }

    /**
     * get Operation URI to create or update SIMS
     * @param sims
     * @return URItarget
     * @throws RmesException
     */
    private IRI getTarget(Documentation sims) throws RmesException {
        IRI target = null;

        if (StringUtils.isNotEmpty(sims.getIdOperation())) {
            target = iriFactory.objectIri(ObjectType.OPERATION, sims.getIdTarget());
        }
        if (StringUtils.isNotEmpty(sims.getIdSeries())) {
            target = iriFactory.objectIri(ObjectType.SERIES, sims.getIdTarget());
        }
        if (StringUtils.isNotEmpty(sims.getIdIndicator())) {
            target = iriFactory.objectIri(ObjectType.INDICATOR, sims.getIdTarget());
        }
        if (target == null || !operationsParentRepository.checkIfParentExists(target.toString())) {
            logger.error("Create or Update sims cancelled - no target");
            throw new RmesException(
                    HttpStatus.BAD_REQUEST,
                    "Operation/Series/Indicator doesn't exist",
                    "id Operation/Series/Indicator doesn't match with an existing Operation/Series/Indicator");
        }
        return target;
    }

    /**
     * Check the existing id is the same that the id to set
     * Update only
     * @param idRequest
     * @param idSims
     * @param idTarget
     * @throws RmesException
     */
    private void checkIdsBeforeUpdate(String idRequest, String idSims, String idTarget) throws RmesException {
        // Check idSims
        if (idRequest == null || idSims == null || !idRequest.equals(idSims)) {
            logger.error("Can't update a documentation if idSims or id don't exist");
            throw new RmesException(
                    HttpStatus.BAD_REQUEST,
                    "idSims can't be null, and must be the same in request",
                    "idSims in param : " + idRequest + " /id in body : " + idSims);
        }
        // Check id Operation/Serie/Indicator
        if (idTarget == null) {
            logger.error("Can't update a documentation if id Operation/Serie/Indicator doesn't exist");
            throw new RmesException(
                    HttpStatus.BAD_REQUEST,
                    "id Operation/Serie/Indicator can't be null",
                    "id Operation/Serie/Indicator or id is null");
        }
        JSONObject existingIdTarget = repoGestion.getResponseAsObject(documentationQueries.getTargetByIdSims(idSims));
        String idDatabase = null;
        if (existingIdTarget != null) {
            idDatabase = (String) existingIdTarget.get(Constants.ID_OPERATION);
            if (idDatabase == null || StringUtils.isEmpty(idDatabase)) {
                idDatabase = (String) existingIdTarget.get(Constants.ID_SERIES);
            }
            if (idDatabase == null || StringUtils.isEmpty(idDatabase)) {
                idDatabase = (String) existingIdTarget.get(Constants.ID_INDICATOR);
            }
        }
        if (existingIdTarget == null || idDatabase == null) {
            logger.error("Can't find Operation/Serie/Indicator linked to the documentation");
            throw new RmesNotFoundException(
                    ErrorCodes.SIMS_UNKNOWN_TARGET, "Operation/Serie/Indicator not found", "Maybe this is a creation");
        }
        if (!idTarget.equals(idDatabase)) {
            logger.error("id Operation/Serie/Indicator and idSims don't match");
            throw new RmesException(
                    HttpStatus.BAD_REQUEST,
                    "id Operation/Serie/Indicator and idSims don't match",
                    "Documentation linked to Operation/Serie/Indicator : " + existingIdTarget);
        }
    }

    /**
     * check idTarget is not null and has no sims yet
     * create only
     * @param idTarget
     * @return
     * @throws RmesException
     */
    private String checkTargetHasNoSimsAndcreateSimsId(String idTarget) throws RmesException {
        if (idTarget == null) {
            logger.error("Can't create a documentation if operation/serie/indicator doesn't exist");
            throw new RmesException(HttpStatus.BAD_REQUEST, "id operation/serie/indicator can't be null", "id is null");
        }
        JSONObject existingIdSims = repoGestion.getResponseAsObject(documentationQueries.getSimsByTarget(idTarget));
        if (existingIdSims != null && existingIdSims.has(Constants.ID_SIMS)) {
            logger.error("Documentation already exists");
            throw new RmesException(
                    HttpStatus.BAD_REQUEST,
                    "Operation/Series/Indicator already has a documentation",
                    "Maybe this is an update");
        }
        return createSimsID();
    }

    /**
     * Load in database the metadataReport to create or update
     * @param sims
     * @param target
     * @throws RmesException
     */
    void saveRdfMetadataReport(Documentation sims, IRI target, ValidationStatus state) throws RmesException {
        Model model = new LinkedHashModel();
        IRI simsUri = iriFactory.objectIri(ObjectType.DOCUMENTATION, sims.getId());
        Resource graph = iriFactory.simsGraph(sims.getId());
        /*Const*/
        model.add(simsUri, RDF.TYPE, SDMX_MM.METADATA_REPORT, graph);
        model.add(simsUri, ADMS.HAS_IDENTIFIER, RdfTriples.string(sims.getId()), graph);
        model.add(simsUri, SDMX_MM.TARGET, target, graph);
        model.add(simsUri, INSEE.VALIDATION_STATE, RdfTriples.string(state), graph);

        /*Optional*/
        RdfTriples.addString(simsUri, RDFS.LABEL, sims.getLabelLg1(), languages.lg1(), model, graph);
        RdfTriples.addString(simsUri, RDFS.LABEL, sims.getLabelLg2(), languages.lg2(), model, graph);

        RdfTriples.addDateTime(simsUri, DCTERMS.CREATED, sims.getCreated(), model, graph);
        RdfTriples.addDateTime(simsUri, DCTERMS.MODIFIED, sims.getUpdated(), model, graph);

        documentationRubricsRepository.addRubricsToModel(model, sims.getId(), graph, sims.getRubrics());

        repoGestion.replaceGraph(graph, model, null);
    }

    /**
     * Generate a new ID
     * Prefer to call prepareCreation instead
     * @return
     * @throws RmesException
     */
    private String createSimsID() throws RmesException {
        logger.info("Generate documentation id");
        JSONObject json = repoGestion.getResponseAsObject(documentationQueries.lastID());
        logger.debug("JSON for documentation id : {}", json);
        if (json.isEmpty()) {
            return "1000";
        }
        String id = json.getString(Constants.ID_SIMS);
        if (id.equals(Constants.UNDEFINED)) {
            return "1000";
        }
        int newId = Integer.parseInt(id) + 1;
        return String.valueOf(newId);
    }

    public MSD buildMSDFromJson(JSONArray jsonMsd) {
        List<MAS> msd = new ArrayList<>();

        JSONUtils.stream(jsonMsd).map(this::buildMSDRubricFromJson).forEach(msd::add);
        return MSD.of(msd);
    }

    public MAS buildMSDRubricFromJson(JSONObject jsonMsdRubric) {
        MAS msd = new MAS();
        if (jsonMsdRubric.has("idMas")) {
            msd.setIdMas(jsonMsdRubric.getString("idMas"));
        }
        if (jsonMsdRubric.has("masLabelLg1")) {
            msd.setMasLabelLg1(jsonMsdRubric.getString("masLabelLg1"));
        }
        if (jsonMsdRubric.has("masLabelLg2")) {
            msd.setMasLabelLg2(jsonMsdRubric.getString("masLabelLg2"));
        }
        if (jsonMsdRubric.has("idParent")) {
            msd.setIdParent(jsonMsdRubric.getString("idParent"));
        }
        if (jsonMsdRubric.has("isPresentational")) {
            msd.setIsPresentational(jsonMsdRubric.getBoolean("isPresentational"));
        }

        return msd;
    }

    public MSD getMSD() throws RmesException {
        return buildMSDFromJson(repoGestion.getResponseAsArray(documentationQueries.msdQuery()));
    }

    public void deleteMetadataReport(String id) throws RmesException {
        getExistingDocumentationTitle(id);
        Resource graph = iriFactory.simsGraph(id);

        repoGestion.executeUpdate(documentationQueries.deleteGraph(graph));
        repositoryPublication.executeUpdate(documentationQueries.deleteGraph(graph));
    }

    public void updateDocumentationTitle(String idSims, String prefLabeLg1, String prefLabelLg2) throws RmesException {
        Model model = new LinkedHashModel();
        IRI simsUri = iriFactory.objectIri(ObjectType.DOCUMENTATION, idSims);
        Resource graph = iriFactory.simsGraph(idSims);

        /*Optional*/
        RdfTriples.addString(
                simsUri,
                RDFS.LABEL,
                documentations.titlePrefixLg1() + " " + prefLabeLg1,
                languages.lg1(),
                model,
                graph);
        RdfTriples.addString(
                simsUri,
                RDFS.LABEL,
                documentations.titlePrefixLg2() + " " + prefLabelLg2,
                languages.lg2(),
                model,
                graph);

        repoGestion.overrideTriplets(simsUri, model, graph);
    }
}
