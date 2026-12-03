package fr.insee.rmes.modules.classifications.nomenclatures.infrastructure.graphdb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.config.BauhausIriFactoryStub;
import fr.insee.rmes.config.GraphsPropertiesStub;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItemAltLabel;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.Narrower;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GraphDBClassificationItemsReadTest {

    private static final String CLASSIFICATION = "naf2025";
    private static final String ITEM = "01.11Z";

    @Mock
    RepositoryGestion repositoryGestion;

    private final BauhausLanguagesProperties languages = new BauhausLanguagesProperties("fr", "en");
    private final ClassificationItemsQueries itemsQueries = new ClassificationItemsQueries(languages);
    private GraphDBClassificationItemsRepository repository;

    @BeforeEach
    void setUp() {
        repository = new GraphDBClassificationItemsRepository(
                null,
                repositoryGestion,
                languages,
                itemsQueries,
                new ClassificationsQueries(languages, GraphsPropertiesStub.stub()),
                BauhausIriFactoryStub.stub(""));
    }

    @Test
    void an_item_carries_its_short_labels_when_it_has_some() throws RmesException {
        when(repositoryGestion.getResponseAsObject(itemsQueries.itemQuery(CLASSIFICATION, ITEM)))
                .thenReturn(new JSONObject().put("itemId", ITEM).put("prefLabelLg1", "Culture"));
        when(repositoryGestion.getResponseAsArray(itemsQueries.itemAltQuery(CLASSIFICATION, ITEM)))
                .thenReturn(
                        new JSONArray().put(new JSONObject().put("length", "30").put("shortLabelLg1", "Cult.")));

        var item = repository.getItem(CLASSIFICATION, ITEM);

        assertThat(item.itemId()).isEqualTo(ITEM);
        assertThat(item.altLabels()).containsExactly(new ClassificationItemAltLabel(null, "Cult.", null, "30"));
    }

    @Test
    void an_item_without_short_labels_has_none() throws RmesException {
        when(repositoryGestion.getResponseAsObject(itemsQueries.itemQuery(CLASSIFICATION, ITEM)))
                .thenReturn(new JSONObject().put("itemId", ITEM));
        when(repositoryGestion.getResponseAsArray(itemsQueries.itemAltQuery(CLASSIFICATION, ITEM)))
                .thenReturn(new JSONArray());

        assertThat(repository.getItem(CLASSIFICATION, ITEM).altLabels()).isNull();
    }

    @Test
    void the_notes_carry_the_validity_dates_of_each_language() throws RmesException {
        when(repositoryGestion.getResponseAsObject(itemsQueries.itemNotesQuery(CLASSIFICATION, ITEM, 2)))
                .thenReturn(new JSONObject()
                        .put("definitionLg1", "Définition")
                        .put("definitionLg1_lg", "fr")
                        .put("definitionLg1ValidFrom", "2020-01-01")
                        .put("definitionLg2ValidUntil", "2024-12-31"));

        var notes = repository.getItemNotes(CLASSIFICATION, ITEM, 2);

        assertThat(notes.definitionLg1()).isEqualTo("Définition");
        assertThat(notes.definitionLg1ValidFrom()).isEqualTo("2020-01-01");
        assertThat(notes.definitionLg2ValidUntil()).isEqualTo("2024-12-31");
    }

    @Test
    void the_narrowers_are_read_in_order() throws RmesException {
        when(repositoryGestion.getResponseAsArray(itemsQueries.itemNarrowersQuery(CLASSIFICATION, ITEM)))
                .thenReturn(new JSONArray()
                        .put(new JSONObject().put("id", "01.11").put("labelLg1", "A"))
                        .put(new JSONObject().put("id", "01.12").put("labelLg1", "B")));

        assertThat(repository.getItemNarrowers(CLASSIFICATION, ITEM))
                .containsExactly(new Narrower("01.11", "A", null), new Narrower("01.12", "B", null));
    }
}
