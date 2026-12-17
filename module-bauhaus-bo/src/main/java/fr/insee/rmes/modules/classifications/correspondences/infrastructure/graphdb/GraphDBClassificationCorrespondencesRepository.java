package fr.insee.rmes.modules.classifications.correspondences.infrastructure.graphdb;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.Correspondence;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.CorrespondenceAssociation;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.CorrespondenceAssociationSummary;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.PartialCorrespondence;
import fr.insee.rmes.modules.classifications.correspondences.domain.port.serverside.ClassificationCorrespondencesRepository;
import fr.insee.rmes.modules.commons.hexagonal.ServerSideAdaptor;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.Deserializer;
import java.util.List;
import org.springframework.stereotype.Repository;

@ServerSideAdaptor
@Repository
public class GraphDBClassificationCorrespondencesRepository implements ClassificationCorrespondencesRepository {

    private final RepositoryGestion repositoryGestion;
    private final ClassificationCorrespondencesQueries queries;

    public GraphDBClassificationCorrespondencesRepository(
            RepositoryGestion repositoryGestion, ClassificationCorrespondencesQueries queries) {
        this.repositoryGestion = repositoryGestion;
        this.queries = queries;
    }

    @Override
    public List<PartialCorrespondence> getCorrespondences() throws RmesException {
        return List.of(Deserializer.deserializeJSONArray(
                repositoryGestion.getResponseAsArray(queries.correspondencesQuery()), PartialCorrespondence[].class));
    }

    @Override
    public Correspondence getCorrespondence(String id) throws RmesException {
        return Deserializer.deserializeJSONObject(
                repositoryGestion.getResponseAsObject(queries.correspondenceQuery(id)), Correspondence.class);
    }

    @Override
    public List<CorrespondenceAssociationSummary> getCorrespondenceAssociations(String id) throws RmesException {
        return List.of(Deserializer.deserializeJSONArray(
                repositoryGestion.getResponseAsArray(queries.correspondenceAssociationsQuery(id)),
                CorrespondenceAssociationSummary[].class));
    }

    @Override
    public CorrespondenceAssociation getCorrespondenceAssociation(String correspondenceId, String associationId)
            throws RmesException {
        return Deserializer.deserializeJSONObject(
                repositoryGestion.getResponseAsObject(
                        queries.correspondenceAssociationQuery(correspondenceId, associationId)),
                CorrespondenceAssociation.class);
    }
}
