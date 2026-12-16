package fr.insee.rmes.modules.operations.legacy.services.operations;

import static fr.insee.rmes.domain.logging.LogSanitizer.forLog;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.*;
import fr.insee.rmes.graphdb.ObjectType;
import fr.insee.rmes.graphdb.ontologies.ADMS;
import fr.insee.rmes.graphdb.ontologies.INSEE;
import fr.insee.rmes.modules.commons.configuration.swagger.model.IdLabelTwoLangs;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausUriBuilder;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfService;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.operation.domain.event.BilingualLabel;
import fr.insee.rmes.modules.operation.domain.event.OperationSaved;
import fr.insee.rmes.modules.operations.legacy.model.Operation;
import fr.insee.rmes.modules.operations.legacy.queries.OperationSeriesQueries;
import fr.insee.rmes.modules.operations.legacy.queries.OperationsOperationQueries;
import fr.insee.rmes.modules.operations.legacy.services.OperationsParentRepository;
import fr.insee.rmes.modules.operations.legacy.services.documentations.LegacyDocumentationRepository;
import fr.insee.rmes.modules.operations.legacy.services.famopeserind_utils.OperationsObjectMapper;
import fr.insee.rmes.modules.operations.operations.domain.model.commands.OperationCommand;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import fr.insee.rmes.modules.shared_kernel.infrastructure.publication.ObjectPublished;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.DateUtils;
import fr.insee.rmes.utils.Deserializer;
import fr.insee.rmes.utils.IdGenerator;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.vocabulary.DCTERMS;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.SKOS;
import org.eclipse.rdf4j.model.vocabulary.XSD;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Repository;

@Repository
public class OperationsRepository extends RdfService {
    private final BauhausLanguagesProperties languages;

    static final Logger logger = LoggerFactory.getLogger(OperationsRepository.class);

    private final OperationsObjectMapper operationsObjectMapper;

    private final LegacyDocumentationRepository legacyDocumentationRepository;

    private final OperationsParentRepository operationsParentRepository;

    private final OperationPublication operationPublication;

    private final OperationsOperationQueries operationsOperationQueries;

    private final OperationSeriesQueries operationSeriesQueries;

    private final BauhausUriBuilder bauhausUriBuilder;

    private final ApplicationEventPublisher events;

    private final BauhausIriFactory iriFactory;

    public OperationsRepository(
            RepositoryGestion repoGestion,
            IdGenerator idGenerator,
            RepositoryPublication repositoryPublication,
            BauhausLanguagesProperties languages,
            ResourcePublisher resourcePublisher,
            OperationsObjectMapper operationsObjectMapper,
            LegacyDocumentationRepository legacyDocumentationRepository,
            OperationsParentRepository operationsParentRepository,
            OperationPublication operationPublication,
            OperationsOperationQueries operationsOperationQueries,
            OperationSeriesQueries operationSeriesQueries,
            BauhausUriBuilder bauhausUriBuilder,
            ApplicationEventPublisher events,
            BauhausIriFactory iriFactory) {
        super(repoGestion, idGenerator, repositoryPublication, resourcePublisher);
        this.iriFactory = iriFactory;
        this.languages = languages;
        this.operationsObjectMapper = operationsObjectMapper;
        this.legacyDocumentationRepository = legacyDocumentationRepository;
        this.operationsParentRepository = operationsParentRepository;
        this.operationPublication = operationPublication;
        this.operationsOperationQueries = operationsOperationQueries;
        this.operationSeriesQueries = operationSeriesQueries;
        this.bauhausUriBuilder = bauhausUriBuilder;
        this.events = events;
    }

    private void validate(Operation operation) throws RmesException {
        if (repoGestion.getResponseAsBoolean(operationsOperationQueries.checkPrefLabelUnicity(
                operation.getId(), operation.getPrefLabelLg1(), languages.lg1()))) {
            throw RmesBadRequestException.coded(
                    ErrorCodes.OPERATION_OPERATION_EXISTING_PREF_LABEL_LG1,
                    "This prefLabelLg1 is already used by another operation.");
        }
        if (repoGestion.getResponseAsBoolean(operationsOperationQueries.checkPrefLabelUnicity(
                operation.getId(), operation.getPrefLabelLg2(), languages.lg2()))) {
            throw RmesBadRequestException.coded(
                    ErrorCodes.OPERATION_OPERATION_EXISTING_PREF_LABEL_LG2,
                    "This prefLabelLg2 is already used by another operation.");
        }
    }

    public Operation getOperationById(String id) throws RmesException {
        return buildOperationFromJson(getOperationJsonById(id));
    }

    public JSONObject getOperationJsonById(String id) throws RmesException {
        JSONObject operation = repoGestion.getResponseAsObject(operationsOperationQueries.operationQuery(id));
        getOperationSeries(id, operation);
        return operation;
    }

    private void getOperationSeries(String id, JSONObject operation) throws RmesException {
        JSONObject series = repoGestion.getResponseAsObject(operationsOperationQueries.seriesQuery(id));
        JSONArray creators = repoGestion.getResponseAsJSONList(
                operationSeriesQueries.getCreatorsById(series.getString(Constants.ID)));
        series.put(Constants.CREATORS, creators);
        operation.put("series", series);
    }

    private Operation buildOperationFromJson(JSONObject operationJson) throws RmesException {
        Operation operation = Deserializer.deserializeJsonString(operationJson.toString(), Operation.class);
        IdLabelTwoLangs series =
                operationsObjectMapper.buildIdLabelTwoLangsFromJson(operationJson.getJSONObject("series"));
        operation.setSeries(series);
        return operation;
    }

    /** Création : l'identifiant est généré, le reste vient de la commande. */
    public String createOperation(OperationCommand command) throws RmesException {
        Operation operation = toOperation(operationsObjectMapper.createId(), command);
        // Tester l'existence de la série
        String idSeries = command.seriesId();
        if (!operationsObjectMapper.checkIfObjectExists(ObjectType.SERIES, idSeries)) {
            throw new RmesNotFoundException(ErrorCodes.OPERATION_UNKNOWN_SERIES, "Unknown series: ", idSeries);
        }
        IRI seriesURI = iriFactory.objectIri(ObjectType.SERIES, idSeries);

        operation.setCreated(DateUtils.getCurrentDate());
        operation.setModified(DateUtils.getCurrentDate());

        createRdfOperation(operation, seriesURI, ValidationStatus.UNPUBLISHED);
        if (logger.isInfoEnabled()) {
            logger.info("Create operation : {} - {}", forLog(operation.getId()), forLog(operation.getPrefLabelLg1()));
        }
        publishOperationSaved(operation, idSeries);

        return operation.getId();
    }

    /** Mise à jour : l'identifiant vient de l'appelant, la commande réécrit l'opération entière. */
    public void setOperation(String id, OperationCommand command) throws RmesException {
        Operation operation = toOperation(id, command);
        operation.setModified(DateUtils.getCurrentDate());

        String status = operationsParentRepository.getValidationStatus(id);
        legacyDocumentationRepository.updateDocumentationTitle(
                operation.getIdSims(), operation.getPrefLabelLg1(), operation.getPrefLabelLg2());
        if (status.equals(ValidationStatus.UNPUBLISHED.getValue()) || status.equals(Constants.UNDEFINED)) {
            createRdfOperation(operation, null, ValidationStatus.UNPUBLISHED);
        } else {
            createRdfOperation(operation, null, ValidationStatus.MODIFIED);
        }
        if (logger.isInfoEnabled()) {
            logger.info("Update operation : {} - {}", forLog(operation.getId()), forLog(operation.getPrefLabelLg1()));
        }
        publishOperationSaved(operation, command.seriesId());
    }

    /**
     * Projette la commande sur le modèle du dépôt. {@code created} (en création) et
     * {@code modified} sont posés par les appelants ci-dessus ; la série n'est liée qu'à la
     * création, par {@code createRdfOperation}.
     */
    private static Operation toOperation(String id, OperationCommand command) {
        Operation operation = Operation.of(id);
        operation.setPrefLabelLg1(command.prefLabelLg1());
        operation.setPrefLabelLg2(command.prefLabelLg2());
        operation.setAltLabelLg1(command.altLabelLg1());
        operation.setAltLabelLg2(command.altLabelLg2());
        operation.setYear(command.year());
        operation.setIdSims(command.idSims());
        operation.setCreated(command.created());
        return operation;
    }

    /**
     * Signale que l'opération vient d'être écrite en RDF. L'IRI de la série n'accompagne l'événement
     * que si l'appelant la connaît : le corps d'une modification ne la porte pas toujours, et le
     * rattachement de l'opération à sa série ne change de toute façon pas à la modification.
     */
    private void publishOperationSaved(Operation operation, String idSeries) {
        events.publishEvent(new OperationSaved(
                bauhausUriBuilder.getCompleteUriPublication(ObjectType.OPERATION.labelType(), operation.getId()),
                operation.getId(),
                idSeries == null
                        ? null
                        : bauhausUriBuilder.getCompleteUriPublication(ObjectType.SERIES.labelType(), idSeries),
                idSeries,
                new BilingualLabel(operation.getPrefLabelLg1(), operation.getPrefLabelLg2()),
                new BilingualLabel(operation.getAltLabelLg1(), operation.getAltLabelLg2())));
    }

    void createRdfOperation(Operation operation, IRI serieUri, ValidationStatus newStatus) throws RmesException {
        validate(operation);

        Model model = new LinkedHashModel();
        IRI operationURI = iriFactory.objectIri(ObjectType.OPERATION, operation.getId());
        /*Const*/
        model.add(operationURI, RDF.TYPE, INSEE.OPERATION, iriFactory.operationsGraph());
        model.add(
                operationURI, ADMS.HAS_IDENTIFIER, RdfTriples.string(operation.getId()), iriFactory.operationsGraph());
        /*Required*/
        model.add(
                operationURI,
                SKOS.PREF_LABEL,
                RdfTriples.string(operation.getPrefLabelLg1(), languages.lg1()),
                iriFactory.operationsGraph());
        model.add(
                operationURI,
                INSEE.VALIDATION_STATE,
                RdfTriples.string(newStatus.toString()),
                iriFactory.operationsGraph());
        /*Optional*/
        RdfTriples.addString(
                operationURI,
                SKOS.PREF_LABEL,
                operation.getPrefLabelLg2(),
                languages.lg2(),
                model,
                iriFactory.operationsGraph());
        RdfTriples.addString(
                operationURI,
                SKOS.ALT_LABEL,
                operation.getAltLabelLg1(),
                languages.lg1(),
                model,
                iriFactory.operationsGraph());
        RdfTriples.addString(
                operationURI,
                SKOS.ALT_LABEL,
                operation.getAltLabelLg2(),
                languages.lg2(),
                model,
                iriFactory.operationsGraph());
        RdfTriples.addDateTime(
                operationURI, DCTERMS.CREATED, operation.getCreated(), model, iriFactory.operationsGraph());
        RdfTriples.addDateTime(
                operationURI, DCTERMS.MODIFIED, operation.getModified(), model, iriFactory.operationsGraph());

        if (operation.getYear() != null) {
            model.add(
                    operationURI,
                    DCTERMS.TEMPORAL,
                    RdfTriples.literal(operation.getYear().toString(), XSD.GYEAR),
                    iriFactory.operationsGraph());
        }

        if (serieUri != null) {
            // case CREATION : link operation to series
            RdfTriples.addUri(operationURI, DCTERMS.IS_PART_OF, serieUri, model, iriFactory.operationsGraph());
            RdfTriples.addUri(serieUri, DCTERMS.HAS_PART, operationURI, model, iriFactory.operationsGraph());
        }

        repoGestion.keepHierarchicalOperationLinks(operationURI, model, iriFactory.operationsGraph());
        repoGestion.loadSimpleObject(operationURI, model);
    }

    public void setOperationValidation(String idOperation) throws RmesException {
        JSONObject operationJson = getOperationJsonById(idOperation);
        operationPublication.publishOperation(idOperation, operationJson, iriFactory.operationsGraph());

        IRI operationURI = iriFactory.objectIri(ObjectType.OPERATION, idOperation);
        logger.info("Validate operation : {}", operationURI);
        events.publishEvent(new ObjectPublished(operationURI, iriFactory.operationsGraph()));
    }
}
