package fr.insee.rmes.modules.classifications.series.infrastructure.graphdb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.config.GraphsPropertiesStub;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.series.domain.model.PartialClassificationSeries;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GraphDBClassificationSeriesRepositoryTest {

    @Mock
    RepositoryGestion repositoryGestion;

    @Test
    void series_are_sorted_by_label_with_their_alt_labels_merged() throws RmesException {
        when(repositoryGestion.getResponseAsArray(any()))
                .thenReturn(new JSONArray()
                        .put(new JSONObject()
                                .put("id", "1")
                                .put("label", "value 1")
                                .put("altLabels", "label"))
                        .put(new JSONObject()
                                .put("id", "1")
                                .put("label", "value 1")
                                .put("altLabels", "value 2"))
                        .put(new JSONObject()
                                .put("id", "2")
                                .put("label", "elabel 1")
                                .put("altLabels", "label"))
                        .put(new JSONObject()
                                .put("id", "3")
                                .put("label", "alabel 1")
                                .put("altLabels", "label")));
        var repository = new GraphDBClassificationSeriesRepository(
                repositoryGestion,
                new ClassificationSeriesQueries(
                        new BauhausLanguagesProperties("fr", "en"), GraphsPropertiesStub.stub()));

        assertThat(repository.getSeries())
                .containsExactly(
                        new PartialClassificationSeries("3", "alabel 1", "label"),
                        new PartialClassificationSeries("2", "elabel 1", "label"),
                        new PartialClassificationSeries("1", "value 1", "label || value 2"));
    }
}
