package fr.insee.rmes.modules.codeslists.legacy.services;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.RmesNotFoundException;
import fr.insee.rmes.exceptions.errors.CodesListErrorCodes;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfService;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.IdGenerator;
import org.apache.http.HttpStatus;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.RDFS;
import org.eclipse.rdf4j.model.vocabulary.SKOS;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.repository.RepositoryException;
import org.eclipse.rdf4j.repository.RepositoryResult;
import org.springframework.stereotype.Repository;

@Repository
public class CodeListPublication extends RdfService {

    public CodeListPublication(
            RepositoryGestion repoGestion,
            IdGenerator idGenerator,
            RepositoryPublication repositoryPublication,
            ResourcePublisher resourcePublisher) {
        super(repoGestion, idGenerator, repositoryPublication, resourcePublisher);
    }

    private void checkIfResourceExists(RepositoryResult<Statement> statements, Resource codeList)
            throws RmesNotFoundException {
        if (!statements.hasNext()) {
            throw new RmesNotFoundException(
                    CodesListErrorCodes.CODE_LIST_UNKNOWN_ID, "CodeList not found", codeList.stringValue());
        }
    }

    private boolean shouldExcludeTriplet(Statement statement) {
        String pred = statement.getPredicate().toString();
        return pred.endsWith("validationState")
                || pred.endsWith(Constants.CREATOR)
                || pred.endsWith(Constants.CONTRIBUTOR)
                || pred.endsWith("lastCodeUriSegment");
    }

    private void publishCodeListAndCodesWithConnection(
            Resource codeListOrCode, Resource graph, RepositoryConnection connection) throws RmesException {
        RepositoryResult<Statement> statements = repoGestion.getStatements(connection, codeListOrCode, graph);

        try {
            checkIfResourceExists(statements, codeListOrCode);

            Model model = new LinkedHashModel();

            while (statements.hasNext()) {
                Statement st = statements.next();

                if (shouldExcludeTriplet(st)) {
                    continue;
                }

                String predicate = st.getPredicate().toString();
                String object = st.getObject().stringValue();
                if (RDFS.SEEALSO.toString().equalsIgnoreCase(predicate)) {
                    publishSeeAlsoTriplets(object, graph, connection);

                    model.add(
                            resourcePublisher.tranformBaseURIToPublish(st.getSubject()),
                            st.getPredicate(),
                            resourcePublisher.tranformBaseURIToPublish(
                                    RdfTriples.iriAsIs(st.getObject().stringValue())),
                            graph);

                } else {
                    model.add(
                            resourcePublisher.tranformBaseURIToPublish(st.getSubject()),
                            st.getPredicate(),
                            st.getObject(),
                            graph);
                }
            }

            addCodesStatement(codeListOrCode, graph, connection);

            Resource codeListPublishResource = resourcePublisher.tranformBaseURIToPublish(codeListOrCode);
            repositoryPublication.publishResource(codeListPublishResource, model, Constants.CODELIST, graph);
        } finally {
            repoGestion.closeStatements(statements);
        }
    }

    /**
     * Publie la liste, la classe OWL qu'elle cite en {@code rdfs:seeAlso} et ses codes. Tous sont lus
     * et publiés dans {@code graph}, le graphe des listes de codes.
     */
    public void publishCodeListAndCodes(Resource codeListOrCode, Resource graph) throws RmesException {
        try (RepositoryConnection connection = repoGestion.getConnection()) {
            publishCodeListAndCodesWithConnection(codeListOrCode, graph, connection);
        } catch (RepositoryException e) {
            throw new RmesException(
                    HttpStatus.SC_INTERNAL_SERVER_ERROR, e.getMessage(), Constants.REPOSITORY_EXCEPTION);
        }
    }

    private void addCodesStatement(Resource codeListOrCode, Resource graph, RepositoryConnection connection)
            throws RmesException {

        RepositoryResult<Statement> statements =
                repoGestion.getStatementsPredicateObject(connection, SKOS.IN_SCHEME, codeListOrCode, graph);
        while (statements.hasNext()) {
            Model model = new LinkedHashModel();
            Statement st = statements.next();
            RepositoryResult<Statement> codeStatements = repoGestion.getStatements(connection, st.getSubject(), graph);
            while (codeStatements.hasNext()) {
                Statement codeStatement = codeStatements.next();

                if (shouldExcludeTriplet(codeStatement)) {
                    continue;
                }

                if (RDF.TYPE
                                .toString()
                                .equalsIgnoreCase(codeStatement.getPredicate().toString())
                        || SKOS.IN_SCHEME
                                .toString()
                                .equalsIgnoreCase(codeStatement.getPredicate().toString())) {
                    model.add(
                            resourcePublisher.tranformBaseURIToPublish(codeStatement.getSubject()),
                            codeStatement.getPredicate(),
                            resourcePublisher.tranformBaseURIToPublish(
                                    RdfTriples.iriAsIs(codeStatement.getObject().stringValue())),
                            graph);
                } else {
                    model.add(
                            resourcePublisher.tranformBaseURIToPublish(codeStatement.getSubject()),
                            codeStatement.getPredicate(),
                            codeStatement.getObject(),
                            graph);
                }
            }
            Resource codePublishResource = resourcePublisher.tranformBaseURIToPublish(st.getSubject());
            repositoryPublication.publishResource(codePublishResource, model, Constants.CODELIST, graph);
        }
    }

    private void publishSeeAlsoTriplets(String seeAlso, Resource graph, RepositoryConnection connection)
            throws RmesException {
        Model model = new LinkedHashModel();

        IRI seeAlsoIri = RdfTriples.iriAsIs(seeAlso);
        RepositoryResult<Statement> statements = repoGestion.getStatements(connection, seeAlsoIri, graph);
        try {
            checkIfResourceExists(statements, seeAlsoIri);

            while (statements.hasNext()) {
                Statement st = statements.next();

                if (shouldExcludeTriplet(st)) {
                    continue;
                }

                model.add(
                        resourcePublisher.tranformBaseURIToPublish(st.getSubject()),
                        st.getPredicate(),
                        st.getObject(),
                        graph);
            }

            Resource codeListPublishResource = resourcePublisher.tranformBaseURIToPublish(seeAlsoIri);
            repositoryPublication.publishResource(codeListPublishResource, model, Constants.CODELIST, graph);

        } catch (RepositoryException e) {
            throw new RmesException(
                    HttpStatus.SC_INTERNAL_SERVER_ERROR, e.getMessage(), Constants.REPOSITORY_EXCEPTION);
        } finally {
            repoGestion.closeStatements(statements);
        }
    }
}
