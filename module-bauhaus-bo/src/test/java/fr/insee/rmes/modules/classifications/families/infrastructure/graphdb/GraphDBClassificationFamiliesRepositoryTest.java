package fr.insee.rmes.modules.classifications.families.infrastructure.graphdb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.config.GraphsPropertiesStub;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.families.domain.model.ClassificationFamily;
import fr.insee.rmes.modules.classifications.families.domain.model.PartialClassificationFamily;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GraphDBClassificationFamiliesRepositoryTest {

    @Mock
    RepositoryGestion repositoryGestion;

    private GraphDBClassificationFamiliesRepository repository() {
        return new GraphDBClassificationFamiliesRepository(
                repositoryGestion,
                new ClassificationFamiliesQueries(
                        new BauhausLanguagesProperties("fr", "en"), GraphsPropertiesStub.stub()));
    }

    @Test
    void families_are_sorted_by_label_ignoring_accents() throws RmesException {
        when(repositoryGestion.getResponseAsArray(any()))
                .thenReturn(new JSONArray()
                        .put(new JSONObject().put("id", "1").put("label", "label 1"))
                        .put(new JSONObject().put("id", "2").put("label", "elabel 1"))
                        .put(new JSONObject().put("id", "3").put("label", "alabel 1"))
                        .put(new JSONObject().put("id", "4").put("label", "élabel 1")));

        assertThat(repository().getFamilies())
                .extracting(PartialClassificationFamily::id)
                .containsExactly("3", "2", "4", "1");
    }

    @Test
    void a_family_ignores_the_language_tags_of_its_labels() throws RmesException {
        when(repositoryGestion.getResponseAsObject(any()))
                .thenReturn(new JSONObject().put("prefLabelLg1", "Famille").put("prefLabelLg1_lg", "fr"));

        assertThat(repository().getFamily("fam1")).isEqualTo(new ClassificationFamily("Famille"));
    }
}
