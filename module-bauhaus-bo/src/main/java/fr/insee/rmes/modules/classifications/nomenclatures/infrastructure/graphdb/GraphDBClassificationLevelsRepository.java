package fr.insee.rmes.modules.classifications.nomenclatures.infrastructure.graphdb;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationLevel;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationLevelMember;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassificationLevel;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.serverside.ClassificationLevelsRepository;
import fr.insee.rmes.modules.commons.hexagonal.ServerSideAdaptor;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.Deserializer;
import java.util.List;
import org.springframework.stereotype.Repository;

@ServerSideAdaptor
@Repository
public class GraphDBClassificationLevelsRepository implements ClassificationLevelsRepository {

    private final RepositoryGestion repositoryGestion;
    private final ClassificationLevelsQueries queries;

    public GraphDBClassificationLevelsRepository(
            RepositoryGestion repositoryGestion, ClassificationLevelsQueries queries) {
        this.repositoryGestion = repositoryGestion;
        this.queries = queries;
    }

    @Override
    public List<PartialClassificationLevel> getLevels(String classificationId) throws RmesException {
        return List.of(Deserializer.deserializeJSONArray(
                repositoryGestion.getResponseAsArray(queries.levelsQuery(classificationId)),
                PartialClassificationLevel[].class));
    }

    @Override
    public ClassificationLevel getLevel(String classificationId, String levelId) throws RmesException {
        return Deserializer.deserializeJSONObject(
                repositoryGestion.getResponseAsObject(queries.levelQuery(classificationId, levelId)),
                ClassificationLevel.class);
    }

    @Override
    public List<ClassificationLevelMember> getLevelMembers(String classificationId, String levelId)
            throws RmesException {
        return List.of(Deserializer.deserializeJSONArray(
                repositoryGestion.getResponseAsArray(queries.levelMembersQuery(classificationId, levelId)),
                ClassificationLevelMember[].class));
    }
}
