package fr.insee.rmes.modules.classifications.families.infrastructure.graphdb;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.families.domain.model.ClassificationFamily;
import fr.insee.rmes.modules.classifications.families.domain.model.ClassificationFamilyMember;
import fr.insee.rmes.modules.classifications.families.domain.model.PartialClassificationFamily;
import fr.insee.rmes.modules.classifications.families.domain.port.serverside.ClassificationFamiliesRepository;
import fr.insee.rmes.modules.commons.hexagonal.ServerSideAdaptor;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.Deserializer;
import fr.insee.rmes.utils.DiacriticSorter;
import java.util.List;
import org.springframework.stereotype.Repository;

@ServerSideAdaptor
@Repository
public class GraphDBClassificationFamiliesRepository implements ClassificationFamiliesRepository {

    private final RepositoryGestion repositoryGestion;
    private final ClassificationFamiliesQueries queries;

    public GraphDBClassificationFamiliesRepository(
            RepositoryGestion repositoryGestion, ClassificationFamiliesQueries queries) {
        this.repositoryGestion = repositoryGestion;
        this.queries = queries;
    }

    @Override
    public List<PartialClassificationFamily> getFamilies() throws RmesException {
        return DiacriticSorter.sort(
                repositoryGestion.getResponseAsArray(queries.familiesQuery()),
                PartialClassificationFamily[].class,
                PartialClassificationFamily::label);
    }

    @Override
    public ClassificationFamily getFamily(String id) throws RmesException {
        return Deserializer.deserializeJSONObject(
                repositoryGestion.getResponseAsObject(queries.familyQuery(id)), ClassificationFamily.class);
    }

    @Override
    public List<ClassificationFamilyMember> getFamilyMembers(String id) throws RmesException {
        return List.of(Deserializer.deserializeJSONArray(
                repositoryGestion.getResponseAsArray(queries.familyMembersQuery(id)),
                ClassificationFamilyMember[].class));
    }
}
