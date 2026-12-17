package fr.insee.rmes.modules.concepts.concept;

import static fr.insee.rmes.modules.concepts.DocumentExportAssertions.assertDownloadableOpenDocument;
import static fr.insee.rmes.testcontainers.GraphDbTestProperties.registerGestionAndDedicatedPublication;
import static org.assertj.core.api.Assertions.assertThat;

import fr.insee.rmes.json.JSONUtils;
import fr.insee.rmes.testcontainers.WithGraphDBContainer;
import org.json.JSONArray;
import org.json.JSONObject;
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
class ConceptEndToEndTest extends WithGraphDBContainer {

    private static final String DISSEMINATION_STATUS_PRIVE = "http://id.insee.fr/codes/base/statutDiffusion/Prive";
    private static final String CREATOR = "http://bauhaus/HIE000000";
    private static final String CONTRIBUTOR = "http://bauhaus/HIE000000";

    private static final String CONCEPT_JSON = """
            {
                "prefLabelLg1": "%%s",
                "prefLabelLg2": "E2E concept",
                "creator": "%s",
                "contributor": "%s",
                "disseminationStatus": "%s",
                "versionableNotes": [
                    {"noteType": "scopeNoteLg1", "content": "<div>Note de portée FR</div>"}
                ]
            }
            """.formatted(CREATOR, CONTRIBUTOR, DISSEMINATION_STATUS_PRIVE);

    private static final String CREATE_CONCEPT_JSON = CONCEPT_JSON.formatted("Concept E2E");

    private static final String UPDATE_CONCEPT_JSON = """
            {
                "prefLabelLg1": "Concept E2E (modifié)",
                "prefLabelLg2": "E2E concept (updated)",
                "creator": "%s",
                "contributor": "%s",
                "disseminationStatus": "%s",
                "versionableNotes": [
                    {"noteType": "scopeNoteLg1", "content": "<div>Note de portée FR (modifiée)</div>"}
                ]
            }
            """.formatted(CREATOR, CONTRIBUTOR, DISSEMINATION_STATUS_PRIVE);

    private static final String CONCEPT_WITH_ALT_LABEL_JSON =
            """
            {
                "prefLabelLg1": "%%s",
                "prefLabelLg2": "%%s",
                "altLabelLg1": ["%%s"],
                "creator": "%s",
                "contributor": "%s",
                "disseminationStatus": "%s",
                "versionableNotes": [
                    {"noteType": "scopeNoteLg1", "content": "<div>Note de portée FR</div>"}
                ]
            }
            """.formatted(CREATOR, CONTRIBUTOR, DISSEMINATION_STATUS_PRIVE);

    @LocalServerPort
    int serverPort;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registerGestionAndDedicatedPublication(registry);
        container
                .withInitFolder("fr/insee/rmes/modules/concepts/concept")
                .withTrigFiles("concept-end-to-end-test.trig");
    }

    private String conceptsBaseUrl() {
        return "http://localhost:" + serverPort + "/api/concepts";
    }

    @Test
    @Order(1)
    @DisplayName("GET /concepts/concept/{id} on unknown id returns 404")
    void not_found_when_concept_id_is_unknown() {
        RestClient restClient = RestClient.create();

        assertGetReturnsNotFound(restClient, conceptsBaseUrl() + "/concept/c-does-not-exist");
    }

    @Test
    @Order(2)
    @DisplayName("POST /concepts/concept creates a concept, GET returns it with collections=[]")
    void create_then_get_concept_round_trips() {
        RestClient restClient = RestClient.create();

        var createResponse = postConcept(restClient, CREATE_CONCEPT_JSON).toEntity(String.class);

        assertThat(createResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String id = createResponse.getBody();
        assertThat(id).as("POST should return a generated id starting with 'c'").startsWith("c");

        var fetched = getJson(restClient, conceptsBaseUrl() + "/concept/" + id);

        JSONObject fetchedJson = new JSONObject(fetched);
        assertThat(fetchedJson.getString("id")).isEqualTo(id);
        assertThat(fetchedJson.getString("prefLabelLg1")).isEqualTo("Concept E2E");
        assertThat(fetchedJson.optString("prefLabelLg2")).isEqualTo("E2E concept");
        assertThat(fetchedJson.getString("disseminationStatus")).isEqualTo(DISSEMINATION_STATUS_PRIVE);
        assertThat(fetchedJson.getString("contributor")).isEqualTo(CONTRIBUTOR);
        assertThat(fetchedJson.getString("validationState")).isEqualTo("Unpublished");
        assertThat(fetchedJson.has("created")).isTrue();
        JSONAssert.assertEquals("""
                {"collections": []}
                """, fetched, false);
    }

    @Test
    @Order(3)
    @DisplayName("PUT /concepts/concept/{id} on an existing concept returns 204")
    void update_existing_concept_returns_no_content() {
        RestClient restClient = RestClient.create();

        String id = createConcept(restClient, CONCEPT_JSON.formatted("Concept E2E 1"));
        assertThat(id).isNotNull();

        var updateResponse = restClient
                .put()
                .uri(conceptsBaseUrl() + "/concept/" + id)
                .body(UPDATE_CONCEPT_JSON)
                .contentType(MediaType.APPLICATION_JSON)
                .retrieve()
                .toBodilessEntity();
        assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    @Test
    @Order(4)
    @DisplayName("Newly-created concepts appear in GET /concepts/toValidate; validation removes them")
    void to_validate_then_validate_workflow() {
        RestClient restClient = RestClient.create();

        String id = createConcept(restClient, CONCEPT_JSON.formatted("Concept E2E 2"));

        var toValidateBefore = getJson(restClient, conceptsBaseUrl() + "/toValidate");
        JSONArray toValidateArray = new JSONArray(toValidateBefore);
        assertThat(toValidateContainsId(toValidateArray, id))
                .as("toValidate list should contain freshly-created concept %s", id)
                .isTrue();

        var validateResponse = restClient
                .put()
                .uri(conceptsBaseUrl() + "/" + id + "/validate")
                .body("[\"%s\"]".formatted(id))
                .contentType(MediaType.APPLICATION_JSON)
                .retrieve()
                .toBodilessEntity();
        assertThat(validateResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        var toValidateAfter = getJson(restClient, conceptsBaseUrl() + "/toValidate");
        assertThat(toValidateContainsId(new JSONArray(toValidateAfter), id))
                .as("validated concept %s must no longer appear in /toValidate", id)
                .isFalse();
    }

    @Test
    @Order(5)
    @DisplayName("GET /concepts lists created concepts")
    void list_all_concepts_contains_created_one() {
        RestClient restClient = RestClient.create();

        String id = createConcept(restClient, CONCEPT_JSON.formatted("Concept E2E 3"));

        var listing = getJson(restClient, conceptsBaseUrl());

        assertThat(listing).contains(id);
    }

    @Test
    @Order(6)
    @DisplayName("GET /concepts/advanced-search lists created concepts with label")
    void advanced_search_contains_created_one() {
        RestClient restClient = RestClient.create();

        String id = createConcept(restClient, CONCEPT_JSON.formatted("Concept E2E 4"));

        var listing = getJson(restClient, conceptsBaseUrl() + "/advanced-search");

        assertThat(listing)
                .as("advanced-search payload should reference newly created concept %s", id)
                .contains(id);
    }

    @Test
    @Order(7)
    @DisplayName("GET /concepts/advanced-search returns the altLabel of a concept")
    void advanced_search_returns_alt_label() {
        RestClient restClient = RestClient.create();

        String conceptWithAltLabelJson = CONCEPT_WITH_ALT_LABEL_JSON.formatted(
                "Concept E2E avec sigle", "E2E concept with acronym", "Sigle E2E");

        String id = createConcept(restClient, conceptWithAltLabelJson);

        var listing = getJson(restClient, conceptsBaseUrl() + "/advanced-search");

        JSONObject created = findById(new JSONArray(listing), id);
        assertThat(created)
                .as("advanced-search payload should reference newly created concept %s", id)
                .isNotNull();
        assertThat(created.optString("altLabel"))
                .as("advanced-search entry must expose the concept altLabel so the front can filter on it")
                .isEqualTo("Sigle E2E");
    }

    @Test
    @Order(8)
    @DisplayName("GET /concepts returns the altLabel of a concept")
    void list_all_concepts_returns_alt_label() {
        RestClient restClient = RestClient.create();

        String conceptWithAltLabelJson = CONCEPT_WITH_ALT_LABEL_JSON.formatted(
                "Concept E2E listé avec sigle", "E2E listed concept with acronym", "Sigle E2E liste");

        String id = createConcept(restClient, conceptWithAltLabelJson);

        var listing = getJson(restClient, conceptsBaseUrl());

        JSONObject created = findById(new JSONArray(listing), id);
        assertThat(created)
                .as("the concepts listing should reference newly created concept %s", id)
                .isNotNull();
        assertThat(created.optString("altLabel"))
                .as("the concepts listing must expose the concept altLabel so the front can filter on it")
                .isEqualTo("Sigle E2E liste");
    }

    @Test
    @Order(9)
    @DisplayName("GET /concepts/concept/{id}/links returns a JSON array for a concept without links")
    void links_endpoint_returns_empty_array_for_isolated_concept() {
        RestClient restClient = RestClient.create();

        String id = createConcept(restClient, CONCEPT_JSON.formatted("Concept E2E 5"));

        var links = getJson(restClient, conceptsBaseUrl() + "/concept/" + id + "/links");

        assertThat(links).isNotNull();
        new JSONArray(links);
    }

    @Test
    @Order(10)
    @DisplayName("GET /concepts/concept/export/{id} returns a downloadable document")
    void export_concept_returns_attachment() {
        RestClient restClient = RestClient.create();

        String id = createConcept(restClient, CONCEPT_JSON.formatted("Concept E2E 6"));

        var exportResponse = restClient
                .get()
                .uri(conceptsBaseUrl() + "/concept/export/" + id)
                .accept(MediaType.APPLICATION_OCTET_STREAM)
                .retrieve()
                .toEntity(byte[].class);

        assertDownloadableOpenDocument(exportResponse, "attachment; filename=");
    }

    @Test
    @Order(11)
    @DisplayName("POST /concepts/concept with a malformed JSON body returns a 4xx/5xx error")
    void post_concept_with_malformed_body_fails() {
        RestClient restClient = RestClient.create();

        postConcept(restClient, "{ not valid json")
                .onStatus(
                        status -> true,
                        (req, res) -> assertThat(res.getStatusCode().is2xxSuccessful())
                                .as("malformed JSON must NOT yield a 2xx response")
                                .isFalse())
                .toBodilessEntity();
    }

    @Test
    @Order(12)
    @DisplayName("DELETE /concepts/{id} removes an isolated concept and a subsequent GET returns 404")
    void delete_isolated_concept_then_get_returns_404() {
        RestClient restClient = RestClient.create();

        String id = createConcept(restClient, CONCEPT_JSON.formatted("Concept E2E 7"));

        var deleteResponse =
                restClient.delete().uri(conceptsBaseUrl() + "/" + id).retrieve().toBodilessEntity();
        assertThat(deleteResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        assertGetReturnsNotFound(restClient, conceptsBaseUrl() + "/concept/" + id);
    }

    @Test
    @Order(13)
    @DisplayName("POST /concepts/concept with a prefLabelLg1 already used returns 400 with the error code")
    void bad_request_when_pref_label_lg1_is_already_used() {
        RestClient restClient = RestClient.create();

        assertCreationRejectedWith(
                restClient, CONCEPT_JSON.formatted("Concept préexistant"), "406_CONCEPT_EXISTING_PREF_LABEL_LG1");
    }

    @Test
    @Order(14)
    @DisplayName("PUT /concepts/concept/{id} keeping its own prefLabelLg1 returns 204")
    void update_keeping_own_pref_label_returns_no_content() {
        RestClient restClient = RestClient.create();
        String json = CONCEPT_JSON.formatted("Concept E2E inchangé");
        String id = createConcept(restClient, json);

        var updateResponse = restClient
                .put()
                .uri(conceptsBaseUrl() + "/concept/" + id)
                .body(json)
                .contentType(MediaType.APPLICATION_JSON)
                .retrieve()
                .toBodilessEntity();

        assertThat(updateResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    }

    private void assertCreationRejectedWith(RestClient restClient, String body, String expectedCode) {
        restClient
                .post()
                .uri(conceptsBaseUrl() + "/concept")
                .body(body)
                .contentType(MediaType.APPLICATION_JSON)
                .exchange((request, response) -> {
                    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(new JSONObject(response.bodyTo(String.class)).getString("code"))
                            .isEqualTo(expectedCode);
                    return null;
                });
    }

    private RestClient.ResponseSpec postConcept(RestClient restClient, String conceptJson) {
        return restClient
                .post()
                .uri(conceptsBaseUrl() + "/concept")
                .body(conceptJson)
                .contentType(MediaType.APPLICATION_JSON)
                .retrieve();
    }

    private String createConcept(RestClient restClient, String conceptJson) {
        return postConcept(restClient, conceptJson).body(String.class);
    }

    private static String getJson(RestClient restClient, String uri) {
        return restClient
                .get()
                .uri(uri)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .body(String.class);
    }

    private static void assertGetReturnsNotFound(RestClient restClient, String uri) {
        restClient
                .get()
                .uri(uri)
                .accept(MediaType.APPLICATION_JSON)
                .retrieve()
                .onStatus(
                        status -> true,
                        (req, res) -> assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND))
                .toBodilessEntity();
    }

    private static JSONObject findById(JSONArray array, String id) {
        return JSONUtils.streamValues(array)
                .filter(JSONObject.class::isInstance)
                .map(JSONObject.class::cast)
                .filter(obj -> id.equals(obj.optString("id")))
                .findFirst()
                .orElse(null);
    }

    private static boolean toValidateContainsId(JSONArray array, String id) {
        return JSONUtils.streamValues(array)
                .filter(JSONObject.class::isInstance)
                .map(JSONObject.class::cast)
                .anyMatch(obj -> id.equals(obj.optString("id")));
    }
}
