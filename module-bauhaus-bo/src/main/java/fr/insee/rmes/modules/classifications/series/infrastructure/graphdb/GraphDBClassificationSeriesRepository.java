package fr.insee.rmes.modules.classifications.series.infrastructure.graphdb;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.series.domain.model.ClassificationSeries;
import fr.insee.rmes.modules.classifications.series.domain.model.ClassificationSeriesMember;
import fr.insee.rmes.modules.classifications.series.domain.model.PartialClassificationSeries;
import fr.insee.rmes.modules.classifications.series.domain.port.serverside.ClassificationSeriesRepository;
import fr.insee.rmes.modules.commons.hexagonal.ServerSideAdaptor;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.Deserializer;
import fr.insee.rmes.utils.DiacriticSorter;
import java.util.List;
import org.springframework.stereotype.Repository;

@ServerSideAdaptor
@Repository
public class GraphDBClassificationSeriesRepository implements ClassificationSeriesRepository {

    private final RepositoryGestion repositoryGestion;
    private final ClassificationSeriesQueries queries;

    public GraphDBClassificationSeriesRepository(
            RepositoryGestion repositoryGestion, ClassificationSeriesQueries queries) {
        this.repositoryGestion = repositoryGestion;
        this.queries = queries;
    }

    @Override
    public List<PartialClassificationSeries> getSeries() throws RmesException {
        return DiacriticSorter.sortGroupingByIdConcatenatingAltLabels(
                        repositoryGestion.getResponseAsArray(queries.seriesQuery()),
                        GraphDBPartialClassificationSeries[].class,
                        GraphDBPartialClassificationSeries::label)
                .stream()
                .map(GraphDBPartialClassificationSeries::toDomain)
                .toList();
    }

    @Override
    public ClassificationSeries getOneSeries(String id) throws RmesException {
        return Deserializer.deserializeJSONObject(
                repositoryGestion.getResponseAsObject(queries.oneSeriesQuery(id)), ClassificationSeries.class);
    }

    @Override
    public List<ClassificationSeriesMember> getSeriesMembers(String id) throws RmesException {
        return List.of(Deserializer.deserializeJSONArray(
                repositoryGestion.getResponseAsArray(queries.seriesMembersQuery(id)),
                ClassificationSeriesMember[].class));
    }
}
