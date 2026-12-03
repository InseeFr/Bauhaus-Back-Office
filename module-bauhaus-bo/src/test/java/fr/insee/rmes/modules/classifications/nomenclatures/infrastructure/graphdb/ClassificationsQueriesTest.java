package fr.insee.rmes.modules.classifications.nomenclatures.infrastructure.graphdb;

import static org.assertj.core.api.Assertions.assertThat;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.config.GraphsPropertiesStub;
import fr.insee.rmes.domain.exceptions.RmesException;
import org.junit.jupiter.api.Test;

class ClassificationsQueriesTest {

    private final ClassificationsQueries classificationsQueries =
            new ClassificationsQueries(new BauhausLanguagesProperties("fr", "en"), GraphsPropertiesStub.stub());

    @Test
    void classification_query_reads_validation_state_from_the_nomenclatures_graph() throws RmesException {
        String query = classificationsQueries.classificationQuery("cpfr21");

        assertThat(query)
                .contains(
                        "GRAPH <http://rdf.insee.fr/graphes/codes/nomenclatures> { ?classification insee:validationState ?validationState }");
    }
}
