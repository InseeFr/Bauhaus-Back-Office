package fr.insee.rmes.modules.ddi.physical_instances.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

/**
 * Valeurs sentinelles (#1566) : une {@code VariableRepresentation} porte une référence optionnelle
 * {@code MissingValuesReference} vers une {@code ManagedMissingValuesRepresentation}, commune aux
 * quatre types de représentation (Code, Numeric, DateTime, Text).
 */
class VariableRepresentationSerializationTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void missingValuesReference_survivesJacksonRoundTrip() throws Exception {
        String json = """
                {
                    "ValueRepresentation": {
                        "$type": "CodeRepresentationBaseType"
                    },
                    "MissingValuesReference": {
                        "$type": "ManagedMissingValuesRepresentation",
                        "URN": "urn:ddi:fr.insee:mmvr-1:1",
                        "Agency": "fr.insee",
                        "ID": "mmvr-1",
                        "Version": "1"
                    }
                }
                """;

        VariableRepresentation rep = mapper.readValue(json, VariableRepresentation.class);
        String out = mapper.writeValueAsString(rep);

        assertThat(out)
                .contains("\"MissingValuesReference\"")
                .contains("\"urn:ddi:fr.insee:mmvr-1:1\"")
                .contains("\"ManagedMissingValuesRepresentation\"");
    }

    @Test
    void valueRepresentation_isReadToTheConcreteRepresentationOfItsTypeDiscriminator() throws Exception {
        String json = """
                {
                    "ValueRepresentation": {
                        "$type": "TextRepresentationBaseType",
                        "MaxLength": 255
                    }
                }
                """;

        VariableRepresentation rep = mapper.readValue(json, VariableRepresentation.class);

        assertThat(rep.valueRepresentation()).isEqualTo(new TextRepresentation(255, null, null, null));
    }

    @Test
    void valueRepresentation_isWrittenWithItsTypeDiscriminator() {
        VariableRepresentation rep = new VariableRepresentation(
                null, new CodeRepresentation(true, Reference.of("fr.insee", "cl-1", "1", "CodeList")), null);

        JsonNode written = mapper.valueToTree(rep);

        assertThat(written.get("ValueRepresentation").get("$type").asText()).isEqualTo("CodeRepresentationBaseType");
        assertThat(written.get("ValueRepresentation").get("BlankIsMissingValue").asBoolean())
                .isTrue();
        assertThat(written.has("CodeRepresentation")).isFalse();
    }

    @Test
    void representationOutsideOfAValueRepresentation_isWrittenWithoutTypeDiscriminator() {
        CodeRepresentation missingCodes =
                new CodeRepresentation(null, Reference.of("fr.insee", "cl-1", "1", "CodeList"));

        JsonNode written = mapper.valueToTree(missingCodes);

        assertThat(written.has("$type")).isFalse();
    }
}
