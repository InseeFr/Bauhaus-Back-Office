package fr.insee.rmes.modules.operations.legacy.services.operations;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.ErrorCodes;
import fr.insee.rmes.exceptions.RmesBadRequestException;
import fr.insee.rmes.exceptions.RmesNotFoundException;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfService;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.operations.legacy.services.OperationsParentRepository;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.IdGenerator;
import org.apache.http.HttpStatus;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.vocabulary.DCTERMS;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.repository.RepositoryException;
import org.eclipse.rdf4j.repository.RepositoryResult;
import org.json.JSONObject;
import org.springframework.stereotype.Component;

@Component
public class OperationPublication extends RdfService {

    private final OperationsParentRepository operationsParentRepository;

    private final BauhausIriFactory iriFactory;

    public OperationPublication(
            RepositoryGestion repoGestion,
            IdGenerator idGenerator,
            RepositoryPublication repositoryPublication,
            ResourcePublisher resourcePublisher,
            OperationsParentRepository operationsParentRepository,
            BauhausIriFactory iriFactory) {
        super(repoGestion, idGenerator, repositoryPublication, resourcePublisher);
        this.iriFactory = iriFactory;
        this.operationsParentRepository = operationsParentRepository;
    }

    String[] ignoredAttrs = {"validationState", "hasPart", Constants.PUBLISHER, Constants.CONTRIBUTOR};

    public void publishOperation(String operationId, JSONObject operationJson, Resource graph) throws RmesException {
        ResourcePublisher.rejectIfAlreadyPublished(
                "Operation", operationId, operationsParentRepository.getFamOpSerValidationStatus(operationId));

        checkSeriesIsPublished(operationId, operationJson);

        Model model = new LinkedHashModel();

        Resource operation = iriFactory.operation(operationId);
        try (RepositoryConnection con = repoGestion.getConnection();
                RepositoryResult<Statement> statements = repoGestion.getStatements(con, operation, graph)) {
            if (!statements.hasNext()) {
                throw new RmesNotFoundException(ErrorCodes.OPERATION_UNKNOWN_ID, "Operation not found", operationId);
            }
            while (statements.hasNext()) {
                Statement st = statements.next();
                // Other URI to transform
                if (st.getPredicate().toString().endsWith("isPartOf")) {
                    model.add(
                            resourcePublisher.tranformBaseURIToPublish(st.getSubject()),
                            st.getPredicate(),
                            resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()),
                            graph);
                } else if (ResourcePublisher.stringEndsWithItemFromList(
                        st.getPredicate().toString(), ignoredAttrs)) {
                    // nothing, wouldn't copy this attr
                }
                // Literals
                else {
                    model.add(
                            resourcePublisher.tranformBaseURIToPublish(st.getSubject()),
                            st.getPredicate(),
                            st.getObject(),
                            graph);
                }
                addHasPartStatements(model, operation, con, graph);
            }
        } catch (RepositoryException e) {
            throw new RmesException(
                    HttpStatus.SC_INTERNAL_SERVER_ERROR, e.getMessage(), Constants.REPOSITORY_EXCEPTION);
        }
        Resource operationToPublishRessource = resourcePublisher.tranformBaseURIToPublish(operation);
        repositoryPublication.publishResource(operationToPublishRessource, model, "operation", graph);
    }

    private void checkSeriesIsPublished(String operationId, JSONObject operationJson) throws RmesException {
        String seriesId = operationJson.getJSONObject("series").getString(Constants.ID);
        String status = operationsParentRepository.getValidationStatus(seriesId);

        if (ResourcePublisher.isUnublished(status)) {
            throw new RmesBadRequestException(
                    ErrorCodes.OPERATION_VALIDATION_UNPUBLISHED_SERIES,
                    "This operation cannot be published before its series is published",
                    "Operation: " + operationId + " ; Series: " + seriesId);
        }
    }

    private void addHasPartStatements(Model model, Resource operation, RepositoryConnection con, Resource graph)
            throws RmesException {
        try (RepositoryResult<Statement> hasPartStatements =
                repoGestion.getStatementsPredicateObject(con, DCTERMS.HAS_PART, operation, graph)) {
            while (hasPartStatements.hasNext()) {
                Statement hpst = hasPartStatements.next();
                model.add(
                        resourcePublisher.tranformBaseURIToPublish(hpst.getSubject()),
                        hpst.getPredicate(),
                        resourcePublisher.tranformBaseURIToPublish((Resource) hpst.getObject()),
                        graph);
            }
        }
    }
}
