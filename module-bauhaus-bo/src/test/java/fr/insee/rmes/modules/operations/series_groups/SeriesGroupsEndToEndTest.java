package fr.insee.rmes.modules.operations.series_groups;

import static fr.insee.rmes.testcontainers.GraphDbTestProperties.registerGestionAndDedicatedPublication;
import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fr.insee.rmes.modules.ddi.operations_mirror.OperationsMirrorConfiguration;
import fr.insee.rmes.testcontainers.WithGraphDBContainer;
import java.util.List;
import java.util.stream.StreamSupport;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.skyscreamer.jsonassert.JSONAssert;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SeriesGroupsEndToEndTest extends WithGraphDBContainer {

    private static final String ISO_8601_LOCAL_DATE_TIME_PATTERN =
            "^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}(:\\d{2})?(\\.\\d+)?$";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String SERIES_ID = "s1033";

    private static final String ORGANISATION = "http://bauhaus/organisations/insee/DG75-L201";

    @LocalServerPort
    int serverPort;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registerGestionAndDedicatedPublication(registry);
        registry.add(OperationsMirrorConfiguration.ENABLED_PROPERTY, () -> "false");
    }

    @BeforeAll
    static void initData() {
        container.withTrigFiles("all-operations-and-indicators.trig");
    }

    private String endpoint() {
        return "http://localhost:" + serverPort + "/api/operations";
    }

    @Test
    @Order(1)
    @DisplayName("Create a series group, read it back, update it then publish it")
    void ok_when_group_created_updated_then_validated() {
        RestClient restClient = RestClient.create();

        String id = restClient
                .post()
                .uri(endpoint() + "/series-group")
                .body("""
                        {
                            "id": "enquetes-menages",
                            "prefLabelLg1": "Enquêtes ménages",
                            "prefLabelLg2": "Household surveys",
                            "descriptionLg1": "Description du groupe",
                            "descriptionLg2": "Group description",
                            "creator": "http://bauhaus/organisations/insee/DG75-L201",
                            "contributor": ["http://bauhaus/organisations/insee/DG75-L201"],
                            "series": ["%s"]
                        }
                        """.formatted(SERIES_ID))
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_PLAIN)
                .retrieve()
                .body(String.class);

        assertThat(id).isEqualTo("enquetes-menages");

        JsonNode fetched = getJson(restClient, "/series-group/" + id);
        assertThat(fetched.get("id").asText()).isEqualTo(id);
        assertThat(fetched.get("prefLabelLg1").asText()).isEqualTo("Enquêtes ménages");
        assertThat(fetched.get("prefLabelLg2").asText()).isEqualTo("Household surveys");
        assertThat(fetched.get("descriptionLg1").asText()).isEqualTo("Description du groupe");
        assertThat(fetched.get("descriptionLg2").asText()).isEqualTo("Group description");
        assertThat(fetched.get("creator").asText()).isEqualTo(ORGANISATION);
        assertThat(texts(fetched.get("contributor"))).containsExactly(ORGANISATION);
        assertThat(fetched.get("validationState").asText()).isEqualTo("Unpublished");
        assertThat(fetched.get("series")).hasSize(1);
        assertThat(fetched.get("series").get(0).get("id").asText()).isEqualTo(SERIES_ID);
        assertThat(fetched.get("series").get(0).get("labelLg1").asText()).isNotBlank();
        String created = fetched.get("created").asText();
        assertThat(created).matches(ISO_8601_LOCAL_DATE_TIME_PATTERN);

        JsonNode list = getJson(restClient, "/series-groups");
        assertThat(list).anySatisfy(group -> {
            assertThat(group.get("id").asText()).isEqualTo(id);
            assertThat(group.get("label").asText()).isEqualTo("Enquêtes ménages");
        });

        JsonNode seriesGroups = getJson(restClient, "/series/" + SERIES_ID + "/series-groups");
        assertThat(ids(seriesGroups)).containsExactly(id);

        var updateResponse = restClient
                .put()
                .uri(endpoint() + "/series-group/" + id)
                .body("""
                        {
                            "id": "ignored",
                            "prefLabelLg1": "Enquêtes ménages v2",
                            "prefLabelLg2": "Household surveys v2",
                            "descriptionLg1": "Description v2",
                            "creator": "http://bauhaus/organisations/insee/DG75-L201",
                            "contributor": ["http://bauhaus/organisations/insee/DG75-L201"],
                            "series": [],
                            "created": "%s"
                        }
                        """.formatted(created))
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_PLAIN)
                .retrieve()
                .toEntity(String.class);
        assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        fetched = getJson(restClient, "/series-group/" + id);
        assertThat(fetched.get("prefLabelLg1").asText()).isEqualTo("Enquêtes ménages v2");
        assertThat(fetched.has("descriptionLg2")).isFalse();
        assertThat(fetched.get("series")).isEmpty();
        assertThat(fetched.get("validationState").asText()).isEqualTo("Unpublished");
        assertThat(fetched.get("created").asText()).isEqualTo(created);

        var validateResponse = restClient
                .put()
                .uri(endpoint() + "/series-group/" + id + "/validate")
                .accept(MediaType.TEXT_PLAIN)
                .retrieve()
                .toEntity(String.class);
        assertThat(validateResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(getJson(restClient, "/series-group/" + id)
                        .get("validationState")
                        .asText())
                .isEqualTo("Validated");

        restClient
                .put()
                .uri(endpoint() + "/series-group/" + id + "/validate")
                .accept(MediaType.TEXT_PLAIN)
                .exchange((request, response) -> {
                    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(new JSONObject(response.bodyTo(String.class)).getInt("code"))
                            .isEqualTo(1301);
                    return null;
                });

        restClient
                .put()
                .uri(endpoint() + "/series-group/" + id)
                .body("""
                        {
                            "prefLabelLg1": "Enquêtes ménages v3",
                            "creator": "http://bauhaus/organisations/insee/DG75-L201",
                            "series": ["%s"],
                            "created": "%s"
                        }
                        """.formatted(SERIES_ID, created))
                .contentType(MediaType.APPLICATION_JSON)
                .retrieve()
                .toBodilessEntity();
        assertThat(getJson(restClient, "/series-group/" + id)
                        .get("validationState")
                        .asText())
                .as("un groupe publié puis modifié passe à Modified")
                .isEqualTo("Modified");
    }

    @Test
    @Order(2)
    @DisplayName("Updating the groups of a series rewrites only the rdfs:member links towards it")
    void ok_when_series_groups_of_a_series_are_replaced() {
        RestClient restClient = RestClient.create();
        createGroup(restClient, "groupe-a");
        createGroup(restClient, "groupe-b");
        restClient
                .put()
                .uri(endpoint() + "/series-group/groupe-a/validate")
                .retrieve()
                .toBodilessEntity();

        putSeriesGroups(restClient, "[\"groupe-a\", \"groupe-b\"]");
        assertThat(ids(getJson(restClient, "/series/" + SERIES_ID + "/series-groups")))
                .contains("groupe-a", "groupe-b");

        putSeriesGroups(restClient, "[\"groupe-b\"]");
        assertThat(ids(getJson(restClient, "/series/" + SERIES_ID + "/series-groups")))
                .doesNotContain("groupe-a")
                .contains("groupe-b");
        assertThat(getJson(restClient, "/series-group/groupe-a")
                        .get("prefLabelLg1")
                        .asText())
                .as("retirer la série d'un groupe ne touche pas au reste du groupe")
                .isEqualTo("Groupe groupe-a");
        assertThat(getJson(restClient, "/series-group/groupe-a")
                        .get("validationState")
                        .asText())
                .as("un groupe publié dont les membres changent depuis la série passe à Modified")
                .isEqualTo("Modified");
    }

    @Test
    @Order(3)
    @DisplayName("POST series group with an identifier already used returns 409")
    void conflict_when_identifier_already_used() {
        RestClient restClient = RestClient.create();
        createGroup(restClient, "groupe-doublon");

        restClient
                .post()
                .uri(endpoint() + "/series-group")
                .body(groupBody("groupe-doublon"))
                .contentType(MediaType.APPLICATION_JSON)
                .exchange((request, response) -> {
                    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
                    return null;
                });
    }

    @Test
    @Order(4)
    @DisplayName("POST series group without identifier, label or creator, or with an invalid identifier, returns 400")
    void bad_request_when_mandatory_fields_are_missing() {
        RestClient restClient = RestClient.create();

        restClient
                .post()
                .uri(endpoint() + "/series-group")
                .body("{}")
                .contentType(MediaType.APPLICATION_JSON)
                .exchange((request, response) -> {
                    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    JSONAssert.assertEquals("""
                            {"errors":[
                              {"field":"id","message":"Ce champ est obligatoire."},
                              {"field":"prefLabelLg1","message":"Ce champ est obligatoire."},
                              {"field":"creator","message":"Ce champ est obligatoire."}
                            ]}
                            """, response.bodyTo(String.class), false);
                    return null;
                });

        restClient
                .post()
                .uri(endpoint() + "/series-group")
                .body(groupBody("pas un identifiant"))
                .contentType(MediaType.APPLICATION_JSON)
                .exchange((request, response) -> {
                    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    JSONAssert.assertEquals("""
                            {"errors":[{"field":"id"}]}
                            """, response.bodyTo(String.class), false);
                    return null;
                });
    }

    @Test
    @Order(5)
    @DisplayName("GET or PUT on an unknown series group returns 404")
    void not_found_when_group_is_unknown() {
        RestClient restClient = RestClient.create();

        restClient.get().uri(endpoint() + "/series-group/inconnu").exchange((request, response) -> {
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            return null;
        });

        restClient
                .put()
                .uri(endpoint() + "/series-group/inconnu")
                .body(groupBody("inconnu"))
                .contentType(MediaType.APPLICATION_JSON)
                .exchange((request, response) -> {
                    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
                    return null;
                });
    }

    private static String groupBody(String id) {
        return """
                {
                    "id": "%s",
                    "prefLabelLg1": "Groupe %s",
                    "creator": "http://bauhaus/organisations/insee/DG75-L201"
                }
                """.formatted(id, id);
    }

    private void createGroup(RestClient restClient, String id) {
        restClient
                .post()
                .uri(endpoint() + "/series-group")
                .body(groupBody(id))
                .contentType(MediaType.APPLICATION_JSON)
                .retrieve()
                .toBodilessEntity();
    }

    private void putSeriesGroups(RestClient restClient, String body) {
        restClient
                .put()
                .uri(endpoint() + "/series/" + SERIES_ID + "/series-groups")
                .body(body)
                .contentType(MediaType.APPLICATION_JSON)
                .retrieve()
                .toBodilessEntity();
    }

    private static List<String> ids(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false)
                .map(node -> node.get("id").asText())
                .toList();
    }

    private static List<String> texts(JsonNode array) {
        return StreamSupport.stream(array.spliterator(), false)
                .map(JsonNode::asText)
                .toList();
    }

    private JsonNode getJson(RestClient restClient, String path) {
        String body = restClient
                .get()
                .uri(endpoint() + path)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(String.class);
        try {
            return MAPPER.readTree(body);
        } catch (Exception e) {
            throw new AssertionError("Unreadable payload: " + body, e);
        }
    }
}
