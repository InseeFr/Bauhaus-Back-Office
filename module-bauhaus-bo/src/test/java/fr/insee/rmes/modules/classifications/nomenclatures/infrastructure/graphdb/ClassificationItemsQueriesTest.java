package fr.insee.rmes.modules.classifications.nomenclatures.infrastructure.graphdb;

import static org.assertj.core.api.Assertions.assertThat;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.domain.exceptions.RmesException;
import org.junit.jupiter.api.Test;

/**
 * Les quatre requêtes d'un poste de nomenclature partagent le même adressage : l'IRI du poste se
 * déduit de l'identifiant de la nomenclature et de celui du poste.
 */
class ClassificationItemsQueriesTest {

    private final ClassificationItemsQueries classificationItemsQueries =
            new ClassificationItemsQueries(new BauhausLanguagesProperties("fr", "en"));

    @Test
    void item_query_addresses_the_item_by_the_uri_of_its_classification() throws RmesException {
        String query = classificationItemsQueries.itemQuery("nafr2", "01.1");

        assertThat(query)
                .contains("\"/codes/nafr2/\"")
                .contains("\"/01.1\"")
                .contains("\"fr\"")
                .contains("\"en\"");
    }

    @Test
    void item_alt_query_addresses_the_item_by_the_uri_of_its_classification() throws RmesException {
        String query = classificationItemsQueries.itemAltQuery("nafr2", "01.1");

        assertThat(query).contains("\"/codes/nafr2/\"").contains("\"/01.1\"").contains("skosxl:literalForm");
    }

    @Test
    void item_notes_query_selects_the_asked_version_of_the_notes() throws RmesException {
        String query = classificationItemsQueries.itemNotesQuery("nafr2", "01.1", 3);

        assertThat(query).contains("\"/codes/nafr2/\"").contains("\"3\"");
    }

    @Test
    void item_narrowers_query_addresses_the_item_by_the_uri_of_its_classification() throws RmesException {
        String query = classificationItemsQueries.itemNarrowersQuery("nafr2", "01.1");

        assertThat(query).contains("\"/codes/nafr2/\"").contains("\"/01.1\"").contains("narrower");
    }
}
