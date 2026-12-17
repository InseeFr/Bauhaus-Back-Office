package fr.insee.rmes.modules.structures.legacy.services.persistence;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfService;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.IdGenerator;
import org.apache.http.HttpStatus;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.repository.RepositoryException;
import org.eclipse.rdf4j.repository.RepositoryResult;
import org.springframework.stereotype.Repository;

@Repository
public class StructurePublication extends RdfService {

    public StructurePublication(
            RepositoryGestion repoGestion,
            IdGenerator idGenerator,
            RepositoryPublication repositoryPublication,
            ResourcePublisher resourcePublisher) {
        super(repoGestion, idGenerator, repositoryPublication, resourcePublisher);
    }

    private void copyTriplet(
            Resource structure, Model model, RepositoryConnection con, String[] denyList, Resource graph)
            throws RmesException {
        try (RepositoryResult<Statement> statements = repoGestion.getStatements(con, structure, graph)) {
            while (statements.hasNext()) {
                Statement st = statements.next();
                String pred = st.getPredicate().toString();
                if (ResourcePublisher.stringEndsWithItemFromList(pred, denyList)) {
                    // nothing, wouldn't copy this attr
                } else if (pred.endsWith("component")) {
                    model.add(
                            resourcePublisher.tranformBaseURIToPublish(st.getSubject()),
                            st.getPredicate(),
                            resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()),
                            graph);

                    copyTriplet(
                            (Resource) st.getObject(),
                            model,
                            con,
                            new String[] {"identifier", "created", "modified"},
                            graph);
                } else if (pred.endsWith("attribute") || pred.endsWith("measure") || pred.endsWith("dimension")) {
                    model.add(
                            resourcePublisher.tranformBaseURIToPublish(st.getSubject()),
                            st.getPredicate(),
                            resourcePublisher.tranformBaseURIToPublish((Resource) st.getObject()),
                            graph);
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
    }

    /**
     * @param graph graphe des structures : celui où la structure et ses spécifications de composants
     *     sont lues en gestion et écrites en publication
     */
    public void publish(Resource structure, Resource graph) throws RmesException {

        Model model = new LinkedHashModel();
        try (RepositoryConnection con = repoGestion.getConnection()) {
            this.copyTriplet(
                    structure,
                    model,
                    con,
                    new String[] {"validationState", Constants.CREATOR, Constants.CONTRIBUTOR},
                    graph);
        }
        Resource structureToPublish = resourcePublisher.tranformBaseURIToPublish(structure);

        repositoryPublication.clearStructureAndComponentForAllRepositories(structureToPublish, graph);
        repositoryPublication.publishResource(structureToPublish, model, "Structure", graph);
    }
}
