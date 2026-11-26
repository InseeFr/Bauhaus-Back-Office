package fr.insee.rmes.modules.ddi.physical_instances.webservice.response;

import static org.assertj.core.api.Assertions.assertThat;

import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialPhysicalInstance;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class PartialPhysicalInstanceResponseTest {

    @Test
    void serializes_the_description_of_the_physical_instance() {
        PartialPhysicalInstanceResponse response = PartialPhysicalInstanceResponse.fromDomain(
                new PartialPhysicalInstance("pi-1", "20260930", null, "fr.insee", "Fichier de septembre"));

        JsonNode json = JsonMapper.builder().build().valueToTree(response);

        assertThat(json.get("label").asString()).isEqualTo("20260930");
        assertThat(json.get("description").asString()).isEqualTo("Fichier de septembre");
    }
}
