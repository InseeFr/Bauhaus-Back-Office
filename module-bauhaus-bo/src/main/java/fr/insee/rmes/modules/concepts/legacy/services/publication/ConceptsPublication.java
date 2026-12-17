package fr.insee.rmes.modules.concepts.legacy.services.publication;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.graphdb.ontologies.XKOS;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfService;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.concepts.collections.infrastructure.graphdb.GraphDBCollectionProperties;
import fr.insee.rmes.modules.concepts.legacy.queries.ConceptConceptsQueries;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.IdGenerator;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.apache.http.HttpStatus;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.vocabulary.DCTERMS;
import org.eclipse.rdf4j.model.vocabulary.SKOS;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.repository.RepositoryException;
import org.eclipse.rdf4j.repository.RepositoryResult;
import org.json.JSONArray;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Component;

@Component
public class ConceptsPublication extends RdfService {

    private final ConceptConceptsQueries conceptConceptsQueries;
    private final GraphDBCollectionProperties collectionProperties;
    private final BauhausIriFactory iriFactory;

    public ConceptsPublication(
            RepositoryGestion repoGestion,
            IdGenerator idGenerator,
            RepositoryPublication repositoryPublication,
            ResourcePublisher resourcePublisher,
            ConceptConceptsQueries conceptConceptsQueries,
            GraphDBCollectionProperties collectionProperties,
            BauhausIriFactory iriFactory) {
        super(repoGestion, idGenerator, repositoryPublication, resourcePublisher);
        this.conceptConceptsQueries = conceptConceptsQueries;
        this.collectionProperties = collectionProperties;
        this.iriFactory = iriFactory;
    }

    String[] notes = {"scopeNote", "definition", "editorialNote"};
    String[] links = {"inScheme", "disseminationStatus", "references"};
    String[] ignoredAttrs = {"validationState", "changeNote", Constants.CREATOR, Constants.CONTRIBUTOR};
    String[] ignoredCollectionAttrs = {"validationState", "isValidated", Constants.CREATOR, Constants.CONTRIBUTOR};

    public void publishConcepts(JSONArray conceptsToPublish, Resource graph) throws RmesException {
        for (int i = 0; i < conceptsToPublish.length(); ++i) {
            String conceptId = conceptsToPublish.getString(i);
            Model model = new LinkedHashModel();
            List<Resource> noteToClear = new ArrayList<>();
            List<Resource> topConceptOfToDelete = new ArrayList<>();
            Resource concept = iriFactory.concept(conceptId);

            try (RepositoryConnection con = repoGestion.getConnection()) {
                List<Statement> conceptStatements = readStatements(con, concept, graph);
                List<Statement> memberStatements = readMemberStatements(con, concept, graph);
                List<String> narrowerIds = narrowerIds(conceptId);
                Set<Resource> published = publishedLinkedResources(conceptStatements, memberStatements, narrowerIds);

                checkTopConceptOf(narrowerIds, published, model, graph);
                try {
                    boolean hasBroader = false;
                    for (Statement st : conceptStatements) {

                        // Notes, transform URI and get attributs
                        hasBroader = prepareOneTripleToPublicationAndCheckIfHasBroader(
                                model, noteToClear, topConceptOfToDelete, con, st, hasBroader, graph, published);
                    }
                    if (!hasBroader) {
                        model.add(
                                resourcePublisher.tranformBaseURIToPublish(concept),
                                SKOS.TOP_CONCEPT_OF,
                                resourcePublisher.tranformBaseURIToPublish(iriFactory.conceptScheme()),
                                graph);
                    }
                } catch (RepositoryException e) {
                    throw new RmesException(
                            HttpStatus.SC_INTERNAL_SERVER_ERROR, e.getMessage(), Constants.REPOSITORY_EXCEPTION);
                }

                publishMemberLinks(memberStatements, published, model, graph);
            }

            Resource conceptToPublish = resourcePublisher.tranformBaseURIToPublish(concept);
            repositoryPublication.publishConcept(conceptToPublish, model, noteToClear, topConceptOfToDelete, graph);
        }
    }

    Boolean prepareOneTripleToPublicationAndCheckIfHasBroader(
            Model model,
            List<Resource> noteToClear,
            List<Resource> topConceptOfToDelete,
            RepositoryConnection con,
            Statement st,
            boolean hasBroader,
            Resource graph,
            Set<Resource> published)
            throws RmesException {

        Resource subject = resourcePublisher.tranformBaseURIToPublish(st.getSubject());
        String predicat = st.getPredicate().toString();

        if (isLinkBetweenConcepts(predicat)
                && !published.contains(resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()))) {
            return hasBroader;
        }
        if (ResourcePublisher.stringEndsWithItemFromList(predicat, notes)) {
            model.add(
                    subject,
                    st.getPredicate(),
                    resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()),
                    graph);
            publishExplanatoryNotes(con, RdfTriples.iri(st.getObject().toString()), model, graph);
            noteToClear.add(resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()));
        }
        // Other URI to transform
        else if (ResourcePublisher.stringEndsWithItemFromList(predicat, links)) {
            model.add(
                    subject,
                    st.getPredicate(),
                    resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()),
                    graph);
        } else if (predicat.endsWith(Constants.RELATED)) {
            model.add(
                    subject,
                    st.getPredicate(),
                    resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()),
                    graph);
            model.add(
                    resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()),
                    SKOS.RELATED,
                    subject,
                    graph);
        } else if (predicat.endsWith(Constants.REPLACES)) {
            model.add(
                    subject,
                    st.getPredicate(),
                    resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()),
                    graph);
            model.add(
                    resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()),
                    DCTERMS.IS_REPLACED_BY,
                    subject,
                    graph);
        } else if (predicat.endsWith(Constants.ISREPLACEDBY)) {
            model.add(
                    subject,
                    st.getPredicate(),
                    resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()),
                    graph);
            model.add(
                    resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()),
                    DCTERMS.REPLACES,
                    subject,
                    graph);
        } else if (predicat.endsWith(Constants.BROADER)) {
            hasBroader = true;
            model.add(
                    subject,
                    st.getPredicate(),
                    resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()),
                    graph);
            model.add(
                    resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()),
                    SKOS.NARROWER,
                    subject,
                    graph);
        }
        // Narrower links
        else if (predicat.endsWith(Constants.NARROWER)) {
            Resource object = resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject());
            topConceptOfToDelete.add(object);
            model.add(subject, st.getPredicate(), object, graph);
            model.add(object, SKOS.BROADER, subject, graph);
        } else if (ResourcePublisher.stringEndsWithItemFromList(predicat, ignoredAttrs)) {
            // nothing, wouldn't copy this attr
        }
        // Literals
        else {
            model.add(subject, st.getPredicate(), st.getObject(), graph);
        }

        return hasBroader;
    }

    private static boolean isLinkBetweenConcepts(String predicate) {
        return Constants.LINKS_BETWEEN_CONCEPTS.stream().anyMatch(predicate::endsWith);
    }

    private List<String> narrowerIds(String conceptId) throws RmesException {
        JSONArray narrowers = repositoryPublication.getResponseAsArray(conceptConceptsQueries.getNarrowers(conceptId));
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < narrowers.length(); i++) {
            ids.add(narrowers.getJSONObject(i).getString("narrowerId"));
        }
        return ids;
    }

    private Set<Resource> publishedLinkedResources(
            List<Statement> conceptStatements, List<Statement> memberStatements, List<String> narrowerIds)
            throws RmesException {
        List<Resource> linked = new ArrayList<>();
        for (Statement st : conceptStatements) {
            if (isLinkBetweenConcepts(st.getPredicate().toString())) {
                linked.add(resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()));
            }
        }
        for (Statement st : memberStatements) {
            linked.add(resourcePublisher.tranformBaseURIToPublish(st.getSubject()));
        }
        for (String id : narrowerIds) {
            linked.add(resourcePublisher.tranformBaseURIToPublish(iriFactory.concept(id)));
        }
        return repositoryPublication.publishedAmong(linked);
    }

    private void checkTopConceptOf(List<String> narrowerIds, Set<Resource> published, Model model, Resource graph)
            throws RmesException {
        for (String id : narrowerIds) {
            Resource narrower = resourcePublisher.tranformBaseURIToPublish(iriFactory.concept(id));
            if (published.contains(narrower)
                    && !repoGestion.getResponseAsBoolean(conceptConceptsQueries.hasBroader(id))) {
                model.add(
                        narrower,
                        SKOS.TOP_CONCEPT_OF,
                        resourcePublisher.tranformBaseURIToPublish(iriFactory.conceptScheme()),
                        graph);
            }
        }
    }

    private List<Statement> readStatements(RepositoryConnection con, Resource subject, Resource graph)
            throws RmesException {
        try (RepositoryResult<Statement> statements = repoGestion.getStatements(con, subject, graph)) {
            return statements.stream().toList();
        } catch (RepositoryException e) {
            throw new RmesException(
                    HttpStatus.SC_INTERNAL_SERVER_ERROR, e.getMessage(), Constants.REPOSITORY_EXCEPTION);
        }
    }

    private List<Statement> readMemberStatements(RepositoryConnection con, Resource concept, Resource graph)
            throws RmesException {
        try (RepositoryResult<Statement> statements =
                repoGestion.getStatementsPredicateObject(con, SKOS.MEMBER, concept, graph)) {
            return statements.stream().toList();
        } catch (RepositoryException e) {
            throw new RmesException(
                    HttpStatus.SC_INTERNAL_SERVER_ERROR, e.getMessage(), Constants.REPOSITORY_EXCEPTION);
        }
    }

    private void publishExplanatoryNotes(RepositoryConnection con, Resource note, Model model, Resource graph)
            throws RmesException {
        try (RepositoryResult<Statement> statements = repoGestion.getStatements(con, note, graph)) {
            String lg = "";
            String xhtml = "";
            Resource subject = null;
            while (statements.hasNext()) {
                Statement st = statements.next();
                String predicat = st.getPredicate().toString();
                subject = resourcePublisher.tranformBaseURIToPublish(st.getSubject());
                if (predicat.endsWith("conceptVersion")) {
                    // nothing, wouldn't copy this attr
                }
                // Literals
                else {
                    if (predicat.endsWith("language")) {
                        lg = st.getObject().toString().substring(1, 3);
                    }
                    if (predicat.endsWith("noteLiteral")) {
                        xhtml = st.getObject()
                                .toString()
                                .substring(1)
                                .replace("\"^^<http://www.w3.org/1999/02/22-rdf-syntax-ns#XMLLiteral>", "");
                    }
                    model.add(subject, st.getPredicate(), st.getObject(), graph);
                }
            }
            Literal plainText = RdfTriples.string(Jsoup.parse(xhtml).text(), lg);
            if (subject == null) {
                throw new RmesException(HttpStatus.SC_NO_CONTENT, "subject can't be null", "");
            }
            model.add(resourcePublisher.tranformBaseURIToPublish(subject), XKOS.PLAIN_TEXT, plainText, graph);
        } catch (RepositoryException e) {
            throw new RmesException(
                    HttpStatus.SC_INTERNAL_SERVER_ERROR, e.getMessage(), Constants.REPOSITORY_EXCEPTION);
        }
    }

    private void publishMemberLinks(
            List<Statement> memberStatements, Set<Resource> published, Model model, Resource graph) {
        for (Statement st : memberStatements) {
            Resource collection = resourcePublisher.tranformBaseURIToPublish(st.getSubject());
            if (published.contains(collection)) {
                model.add(
                        collection,
                        st.getPredicate(),
                        resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()),
                        graph);
            }
        }
    }

    public void publishCollection(JSONArray collectionsToValidate, Resource graph) throws RmesException {

        for (int i = 0; i < collectionsToValidate.length(); ++i) {
            String collectionId = collectionsToValidate.getString(i);
            Model model = new LinkedHashModel();
            Resource collection = collectionProperties.getResourceIRI(collectionId);
            try (RepositoryConnection con = repoGestion.getConnection()) {
                List<Statement> statements = readStatements(con, collection, graph);
                Set<Resource> publishedMembers = repositoryPublication.publishedAmong(statements.stream()
                        .filter(st -> st.getPredicate().toString().endsWith("member"))
                        .map(st -> resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()))
                        .toList());
                for (Statement st : statements) {
                    String predicate = st.getPredicate().toString();
                    if (predicate.endsWith("member")) {
                        Resource member = resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject());
                        if (publishedMembers.contains(member)) {
                            model.add(
                                    resourcePublisher.tranformBaseURIToPublish(st.getSubject()),
                                    st.getPredicate(),
                                    member,
                                    graph);
                        }
                    } else if (ResourcePublisher.stringEndsWithItemFromList(predicate, ignoredCollectionAttrs)) {
                        // not copied: gestion-only metadata, validation status included
                    } else {
                        model.add(
                                resourcePublisher.tranformBaseURIToPublish(st.getSubject()),
                                st.getPredicate(),
                                st.getObject(),
                                graph);
                    }
                }
            } catch (RepositoryException e) {
                throw new RmesException(
                        HttpStatus.SC_INTERNAL_SERVER_ERROR, e.getMessage(), Constants.REPOSITORY_EXCEPTION);
            }
            Resource collectionToPublish = resourcePublisher.tranformBaseURIToPublish(collection);
            repositoryPublication.publishResource(collectionToPublish, model, Constants.COLLECTION, graph);
        }
    }
}
