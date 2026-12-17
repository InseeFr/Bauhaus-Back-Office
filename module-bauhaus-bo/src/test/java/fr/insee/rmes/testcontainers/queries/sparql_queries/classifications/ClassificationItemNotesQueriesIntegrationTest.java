package fr.insee.rmes.testcontainers.queries.sparql_queries.classifications;

import static org.assertj.core.api.Assertions.assertThat;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.graphdb.RepositoryInitiator;
import fr.insee.rmes.graphdb.RepositoryUtils;
import fr.insee.rmes.modules.classifications.nomenclatures.infrastructure.graphdb.ClassificationItemsQueries;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.testcontainers.WithGraphDBContainer;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("integration")
class ClassificationItemNotesQueriesIntegrationTest extends WithGraphDBContainer {

    private final RepositoryGestion repositoryGestion = new RepositoryGestion(
            getRdfGestionConnectionDetails(), new RepositoryUtils(null, RepositoryInitiator.Type.DISABLED));

    private final ClassificationItemsQueries queries =
            new ClassificationItemsQueries(new BauhausLanguagesProperties("fr", "en"));

    @BeforeAll
    static void initData() {
        container.withTrigFiles("classifications-item-notes-validity-it.trig");
    }

    @Test
    void item_notes_query_returns_the_validity_dates_of_each_language_of_a_note() throws RmesException {
        JSONObject notes = repositoryGestion.getResponseAsObject(queries.itemNotesQuery("clsValidity-it", "01", 1));

        assertThat(notes.getString("definitionLg1")).isEqualTo("Définition");
        assertThat(notes.getString("definitionLg1ValidFrom")).startsWith("2020-01-01");
        assertThat(notes.getString("definitionLg1ValidUntil")).startsWith("2024-12-31");
        assertThat(notes.getString("definitionLg2ValidFrom")).startsWith("2021-06-01");
        assertThat(notes.has("definitionLg2ValidUntil")).isFalse();
    }

    @Test
    void item_notes_query_omits_the_validity_dates_of_a_note_that_has_none() throws RmesException {
        JSONObject notes = repositoryGestion.getResponseAsObject(queries.itemNotesQuery("clsValidity-it", "01", 1));

        assertThat(notes.getString("scopeNoteLg1")).isEqualTo("Note sans dates");
        assertThat(notes.has("scopeNoteLg1ValidFrom")).isFalse();
        assertThat(notes.has("scopeNoteLg1ValidUntil")).isFalse();
    }
}
