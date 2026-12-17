package fr.insee.rmes.modules.operations.legacy.services.documentations.documents;

import fr.insee.rmes.Constants;
import fr.insee.rmes.DocumentsStorageProperties;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.ErrorCodes;
import fr.insee.rmes.exceptions.RmesNotFoundException;
import fr.insee.rmes.graphdb.ObjectType;
import fr.insee.rmes.json.JSONUtils;
import fr.insee.rmes.modules.commons.configuration.StorageProperties;
import fr.insee.rmes.modules.commons.domain.model.Document;
import fr.insee.rmes.modules.commons.domain.port.serverside.FilesOperations;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfService;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.operations.legacy.queries.OperationDocumentsQueries;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.IdGenerator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.apache.http.HttpStatus;
import org.eclipse.rdf4j.model.*;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.impl.SimpleIRI;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.repository.RepositoryException;
import org.eclipse.rdf4j.repository.RepositoryResult;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class DocumentsPublication extends RdfService {

    private final DocumentsRepository documentsRepository;

    private final FilesOperations filesOperations;

    static final Logger logger = LoggerFactory.getLogger(DocumentsPublication.class);
    private final StorageProperties storageProperties;

    private final DocumentsStorageProperties documentsStorage;

    private final OperationDocumentsQueries operationDocumentsQueries;

    private final BauhausIriFactory iriFactory;

    public DocumentsPublication(
            RepositoryGestion repoGestion,
            IdGenerator idGenerator,
            RepositoryPublication repositoryPublication,
            ResourcePublisher resourcePublisher,
            DocumentsRepository documentsRepository,
            FilesOperations filesOperations,
            StorageProperties storageProperties,
            DocumentsStorageProperties documentsStorage,
            OperationDocumentsQueries operationDocumentsQueries,
            BauhausIriFactory iriFactory) {
        super(repoGestion, idGenerator, repositoryPublication, resourcePublisher);
        this.iriFactory = iriFactory;
        this.documentsRepository = documentsRepository;
        this.filesOperations = filesOperations;
        this.storageProperties = storageProperties;
        this.documentsStorage = documentsStorage;
        this.operationDocumentsQueries = operationDocumentsQueries;
    }

    /**
     * Pre-check executed before any publication write : collects the ids of the documents
     * referenced by the SIMS whose physical file is absent from the management storage.
     * Mirrors the existence check already used on the export path
     * ({@link DocumentsUtils#existsInStorage(String)}) so that a publication can be blocked
     * upfront instead of failing half-way through copying files.
     *
     * @param idSims the SIMS identifier
     * @return the ids of the missing documents (empty if every document exists)
     */
    public Set<String> findMissingDocuments(String idSims) throws RmesException {
        JSONArray listDoc = documentsRepository.getListDocumentSims(idSims);
        Set<String> missingDocuments = new HashSet<>();
        for (Object doc : listDoc) {
            JSONObject document = (JSONObject) doc;
            String filename = DocumentsRepository.getDocumentNameFromUrl(
                    DocumentsRepository.getDocumentUrlFromDocument(document));
            if (!documentsRepository.existsInStorage(filename)) {
                missingDocuments.add(document.getString(Constants.ID));
            }
        }
        return missingDocuments;
    }

    /**
     * Publie les documents et les liens cités par le rapport : chacun est relu et remplacé dans le
     * graphe donné, celui des documents, un triplet relu sans graphe nommé n'en portant aucun hors de
     * GraphDB.
     */
    public void publishAllDocumentsInSims(String idSims, Resource graph) throws RmesException {

        // Get all documents
        JSONArray listDoc = documentsRepository.getListDocumentSims(idSims);

        Map<Integer, String> mapIdUrls = new HashMap<>();
        listDoc.forEach(doc -> mapIdUrls.put(
                documentsRepository.getIdFromJson((JSONObject) doc),
                DocumentsRepository.getDocumentUrlFromDocument((JSONObject) doc)));

        for (Map.Entry<Integer, String> doc : mapIdUrls.entrySet()) {
            String docId = doc.getKey().toString();
            String originalPath = doc.getValue();
            String filename = DocumentsRepository.getDocumentNameFromUrl(originalPath);
            // Publish the physical files

            filesOperations.copy(
                    new Document(this.storageProperties.directoryGestion(), filename),
                    new Document(this.storageProperties.directoryPublication(), filename));

            // Change url in document (getModelToPublish) and publish the RDF
            Resource document = iriFactory.objectIriPublication(ObjectType.DOCUMENT, docId);
            repositoryPublication.publishResource(
                    document, getModelToPublish(docId, filename, graph), ObjectType.DOCUMENT.labelType(), graph);
        }

        // Get all links
        JSONArray listLinks = documentsRepository.getListLinksSims(idSims);
        for (Object link : listLinks) {
            String id = documentsRepository.getIdFromJson((JSONObject) link).toString();
            Resource linkResource = iriFactory.objectIriPublication(ObjectType.LINK, id);
            repositoryPublication.publishResource(
                    linkResource, getLinkModelToPublish(id, graph), ObjectType.LINK.labelType(), graph);
        }
    }

    private Model getModelToPublish(String documentId, String filename, Resource graph) throws RmesException {
        Model model = new LinkedHashModel();
        Resource document = iriFactory.document(documentId);

        RepositoryResult<Statement> documentStatements = null;

        try (RepositoryConnection con = repoGestion.getConnection()) {
            documentStatements = repoGestion.getStatements(con, document, graph);

            if (!documentStatements.hasNext()) {
                throw new RmesNotFoundException(ErrorCodes.DOCUMENT_UNKNOWN_ID, "Document not found", documentId);
            }
            while (documentStatements.hasNext()) {
                Statement st = documentStatements.next();
                if (st.getPredicate().toString().endsWith(Constants.URL)) {
                    Resource subject = resourcePublisher.tranformBaseURIToPublish(st.getSubject());
                    IRI predicate = RdfTriples.iriAsIs(resourcePublisher
                            .tranformBaseURIToPublish(st.getPredicate())
                            .stringValue());
                    String newUrl = documentsStorage.baseUrl() + "/" + filename;
                    logger.info("Publishing document : {}", newUrl);
                    Value object = RdfTriples.iri(newUrl);
                    model.add(subject, predicate, object, graph);
                } else {
                    Resource subject = resourcePublisher.tranformBaseURIToPublish(st.getSubject());
                    renameAndAddTripleToModel(model, st, subject, graph);
                }
            }
        } catch (RepositoryException | RmesException _) {
            model = getModelWithErrorToPublish(documentId, filename, graph);
        } finally {
            if (documentStatements != null) {
                repoGestion.closeStatements(documentStatements);
            }
        }
        return model;
    }

    private Model getModelWithErrorToPublish(String documentId, String filename, Resource graph) throws RmesException {
        logger.error("PUBLISHING A DOCUMENT WITH RDF ERROR (URL)");
        Model model = new LinkedHashModel();
        Resource document = iriFactory.document(documentId);

        try {
            JSONArray tuples =
                    repoGestion.getResponseAsArray(operationDocumentsQueries.getDocumentPredicatesAndObjects(document));

            if (tuples.isEmpty()) {
                throw new RmesNotFoundException(ErrorCodes.DOCUMENT_UNKNOWN_ID, "Document not found", documentId);
            }

            transformTuplesToPublish(filename, model, document, tuples, graph);
        } catch (RepositoryException e) {
            throw new RmesException(
                    HttpStatus.SC_INTERNAL_SERVER_ERROR, e.getMessage(), Constants.REPOSITORY_EXCEPTION);
        }
        return model;
    }

    private void transformTuplesToPublish(
            String filename, Model model, Resource document, JSONArray tuples, Resource graph) {
        Resource newSubject = resourcePublisher.tranformBaseURIToPublish(document);

        JSONUtils.stream(tuples).forEach(tuple -> {
            String predicatString = tuple.getString("predicat");
            IRI predicate = (SimpleIRI) resourcePublisher.tranformBaseURIToPublish(RdfTriples.iri(predicatString));
            Value object;
            if (predicatString.endsWith(Constants.URL)) {
                String newUrl = documentsStorage.baseUrl() + "/" + filename;
                logger.info("Publishing document : {}", newUrl);
                object = RdfTriples.iri(newUrl);
            } else {
                String objectString = tuple.getString("obj");
                try {
                    object = RdfTriples.iri(objectString);
                    object = resourcePublisher.tranformBaseURIToPublish((Resource) object);

                } catch (IllegalArgumentException _) {
                    object = RdfTriples.string(objectString);
                }
            }
            model.add(newSubject, predicate, object, graph);
        });
    }

    private Model getLinkModelToPublish(String linkId, Resource graph) throws RmesException {
        Model model = new LinkedHashModel();
        Resource link = iriFactory.link(linkId);

        RepositoryConnection con = repoGestion.getConnection();
        RepositoryResult<Statement> linkStatements = null;

        try (con) {
            linkStatements = repoGestion.getStatements(con, link, graph);
            if (!linkStatements.hasNext()) {
                throw new RmesNotFoundException(ErrorCodes.LINK_UNKNOWN_ID, "Link not found", linkId);
            }
            while (linkStatements.hasNext()) {
                Statement st = linkStatements.next();
                Resource subject = resourcePublisher.tranformBaseURIToPublish(st.getSubject());
                renameAndAddTripleToModel(model, st, subject, graph);
            }
        } catch (RepositoryException e) {
            throw new RmesException(
                    HttpStatus.SC_INTERNAL_SERVER_ERROR, e.getMessage(), Constants.REPOSITORY_EXCEPTION);
        } finally {
            if (linkStatements != null) {
                repoGestion.closeStatements(linkStatements);
            }
        }
        return model;
    }

    private void renameAndAddTripleToModel(Model model, Statement st, Resource subject, Resource graph) {
        IRI predicate = RdfTriples.iriAsIs(
                resourcePublisher.tranformBaseURIToPublish(st.getPredicate()).stringValue());
        Value object = st.getObject();
        if (st.getObject() instanceof Resource resource) {
            object = resourcePublisher.tranformBaseURIToPublish(resource);
        }
        model.add(subject, predicate, object, graph);
    }
}
