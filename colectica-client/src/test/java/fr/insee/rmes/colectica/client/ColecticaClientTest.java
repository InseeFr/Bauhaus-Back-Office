package fr.insee.rmes.colectica.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import fr.insee.rmes.colectica.client.auth.ColecticaCredentials;
import fr.insee.rmes.colectica.client.dto.ColecticaAdvancedItem;
import fr.insee.rmes.colectica.client.dto.ColecticaAdvancedResponse;
import fr.insee.rmes.colectica.client.dto.ColecticaCreateItemRequest;
import fr.insee.rmes.colectica.client.dto.ColecticaItem;
import fr.insee.rmes.colectica.client.dto.ColecticaItemResponse;
import fr.insee.rmes.colectica.client.dto.ColecticaResponse;
import fr.insee.rmes.colectica.client.dto.ColecticaSetItem;
import fr.insee.rmes.colectica.client.dto.ColecticaTypedSetItem;
import fr.insee.rmes.colectica.client.dto.GetDescriptionsRequest;
import fr.insee.rmes.colectica.client.dto.UpdateItemStateRequest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ColecticaClientTest {

    private static final String BASE_API_URL = "http://colectica.example.com/api/v1/";
    private static final String BASE_SERVER_URL = "http://colectica.example.com";
    private static final String TOKEN = "test-token-123";
    private static final String LOGICAL_PRODUCT_TYPE = "965c8d28-7d48-4950-bea7-04b27e52bb9b";
    private static final String PHYSICAL_INSTANCE_TYPE = "a51e85bb-6259-4488-8df2-f08cb43485f8";
    private static final String CATEGORY_TYPE = "7e47c269-bcab-40f7-a778-af7bbc4e3d00";

    private record Fixture(ColecticaClient client, MockRestServiceServer server) {}

    /** Fixture whose token is a fixed supplier returning {@link #TOKEN}. */
    private Fixture newFixture() {
        return newFixture(new ColecticaCredentials.BearerToken(() -> TOKEN));
    }

    private Fixture newFixture(ColecticaCredentials credentials) {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        return new Fixture(new ColecticaClient(builder.build(), BASE_API_URL, BASE_SERVER_URL, credentials), server);
    }

    private static final String EMPTY_QUERY_RESPONSE = "{\"TotalResults\":0,\"ReturnedResults\":0,\"Results\":[]}";

    /** Expects a /token/createtoken call and issues {@code accessToken}. */
    private static void expectTokenIssued(MockRestServiceServer server, String accessToken) {
        server.expect(requestTo(BASE_SERVER_URL + "/token/createtoken"))
                .andRespond(withSuccess("{\"access_token\":\"" + accessToken + "\"}", MediaType.APPLICATION_JSON));
    }

    /** Expects a _query call carrying {@code token} and answers with no result. */
    private static void expectEmptyQuery(MockRestServiceServer server, String token) {
        server.expect(requestTo(BASE_API_URL + "_query"))
                .andExpect(header("Authorization", "Bearer " + token))
                .andRespond(withSuccess(EMPTY_QUERY_RESPONSE, MediaType.APPLICATION_JSON));
    }

    /** Expects a _query call carrying {@code token} and rejects it as unauthorized. */
    private static void expectUnauthorizedQuery(MockRestServiceServer server, String token) {
        server.expect(requestTo(BASE_API_URL + "_query"))
                .andExpect(header("Authorization", "Bearer " + token))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
    }

    /** Le healthcheck sonde Colectica par la recherche la moins coûteuse : un seul résultat, tous types confondus. */
    @Test
    void ping_postsAnAuthenticatedQueryLimitedToOneResult() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andExpect(jsonPath("$.maxResults").value(1))
                .andRespond(withSuccess(EMPTY_QUERY_RESPONSE, MediaType.APPLICATION_JSON));

        f.client.ping();

        f.server.verify();
    }

    @Test
    void queryInSet_restrictsTheSearchToTheSetOfTheGivenRootItem() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andExpect(jsonPath("$.itemTypes[0]").value(CATEGORY_TYPE))
                .andExpect(jsonPath("$.searchLatestVersion").value(true))
                .andExpect(jsonPath("$.searchSets[0].agencyId").value("fr.insee"))
                .andExpect(jsonPath("$.searchSets[0].identifier").value("cl-1"))
                .andExpect(jsonPath("$.searchSets[0].version").value(3))
                .andExpect(jsonPath("$.maxResults").value(ColecticaClient.MAX_QUERY_RESULTS))
                .andRespond(withSuccess(
                        "{\"Results\":[{\"Identifier\":\"cat-1\",\"AgencyId\":\"fr.insee\",\"Version\":1,"
                                + "\"Label\":{\"fr-FR\":\"Agriculture\"}}],\"TotalResults\":1,\"ReturnedResults\":1}",
                        MediaType.APPLICATION_JSON));

        ColecticaResponse response =
                f.client.queryInSet(List.of(CATEGORY_TYPE), new ColecticaSetItem("cl-1", 3, "fr.insee"));

        f.server.verify();
        assertThat(response.results()).singleElement().satisfies(item -> {
            assertThat(item.identifier()).isEqualTo("cat-1");
            assertThat(item.label()).containsEntry("fr-FR", "Agriculture");
        });
    }

    @Test
    void query_by_user_ids_searches_the_latest_items_of_the_given_types_whose_user_id_is_one_of_the_terms() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andExpect(jsonPath("$.itemTypes[0]").value(LOGICAL_PRODUCT_TYPE))
                .andExpect(jsonPath("$.searchLatestVersion").value(true))
                .andExpect(jsonPath("$.searchTerms[0]").value("http://id.insee.fr/operations/serie/s2030"))
                .andExpect(jsonPath("$.searchTerms[1]").value("http://bauhaus/operations/serie/s2030"))
                .andExpect(jsonPath("$.searchTargets[0]").value("UserId"))
                .andExpect(jsonPath("$.searchSets").doesNotExist())
                .andRespond(withSuccess(
                        "{\"Results\":[{\"Identifier\":\"grp-1\",\"AgencyId\":\"fr.insee\",\"Version\":2}],"
                                + "\"TotalResults\":1,\"ReturnedResults\":1}",
                        MediaType.APPLICATION_JSON));

        ColecticaResponse response = f.client.queryByUserIds(
                List.of(LOGICAL_PRODUCT_TYPE),
                List.of("http://id.insee.fr/operations/serie/s2030", "http://bauhaus/operations/serie/s2030"));

        f.server.verify();
        assertThat(response.results()).singleElement().satisfies(item -> {
            assertThat(item.identifier()).isEqualTo("grp-1");
            assertThat(item.version()).isEqualTo(2);
        });
    }

    @Test
    void query_postsItemTypesWithBearerTokenAndMapsResponse() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andExpect(jsonPath("$.itemTypes[0]").value(LOGICAL_PRODUCT_TYPE))
                .andExpect(jsonPath("$.searchLatestVersion").value(true))
                .andRespond(withSuccess(
                        "{\"Results\":[{\"Identifier\":\"lp-1\",\"AgencyId\":\"fr.insee\"}],"
                                + "\"TotalResults\":1,\"ReturnedResults\":1}",
                        MediaType.APPLICATION_JSON));

        ColecticaResponse response = f.client.query(List.of(LOGICAL_PRODUCT_TYPE));

        f.server.verify();
        assertThat(response.totalResults()).isEqualTo(1);
        assertThat(response.results().get(0).identifier()).isEqualTo("lp-1");
    }

    @Test
    void queryAdvanced_postsAdvancedQueryWithResultsIncludeAllAndMapsPropertyBags() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query/advanced"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andExpect(jsonPath("$.itemTypes[0]").value(PHYSICAL_INSTANCE_TYPE))
                .andExpect(jsonPath("$.searchLatestVersion").value(true))
                .andExpect(jsonPath("$.resultsIncludeAll").value(true))
                .andExpect(jsonPath("$.searchDepricatedItems").value(false))
                .andRespond(withSuccess("""
                {
                  "Results": [
                    {
                      "AgencyId": "fr.insee",
                      "Identifier": "2ded665b-f513-489a-8c7a-8778f5ffc7de",
                      "Version": 1,
                      "IsDeprecated": false,
                      "ItemType": "a51e85bb-6259-4488-8df2-f08cb43485f8",
                      "TextProperties": {
                        "dcTitle": [{"Value": "20260625 EDE", "LanguageTag": "fr-FR"}],
                        "label": [{"Value": "20260625 EDE", "LanguageTag": "fr-FR"}]
                      },
                      "DateProperties": {"versionDate": ["2026-06-29T14:26:32.961778"]},
                      "BooleanProperties": {"isPublished": false}
                    }
                  ],
                  "ReturnedResults": 1,
                  "NextResult": null
                }
                """, MediaType.APPLICATION_JSON));

        ColecticaAdvancedResponse response = f.client.queryAdvanced(List.of(PHYSICAL_INSTANCE_TYPE));

        f.server.verify();
        assertThat(response.returnedResults()).isEqualTo(1);
        ColecticaAdvancedItem item = response.results().get(0);
        assertThat(item.identifier()).isEqualTo("2ded665b-f513-489a-8c7a-8778f5ffc7de");
        assertThat(item.agencyId()).isEqualTo("fr.insee");
        assertThat(item.dateProperties().get("versionDate")).containsExactly("2026-06-29T14:26:32.961778");
        assertThat(item.textProperties().get("label").get(0).value()).isEqualTo("20260625 EDE");
        assertThat(item.booleanProperties().get("isPublished")).isFalse();
    }

    @Test
    void queryAdvanced_logsRawColecticaResponseWhenDebugIsEnabled() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query/advanced"))
                .andRespond(withSuccess(
                        "{\"Results\":[{\"Identifier\":\"pi-1\",\"TextProperties\":{}}],\"ReturnedResults\":1}",
                        MediaType.APPLICATION_JSON));

        Logged<ColecticaAdvancedResponse> logged =
                withDebugLogs(() -> f.client.queryAdvanced(List.of(PHYSICAL_INSTANCE_TYPE)));

        assertThat(logged.result().results().get(0).identifier()).isEqualTo("pi-1");
        assertThat(logged.messages())
                .anyMatch(message -> message.contains("_query/advanced") && message.contains("TextProperties"));
    }

    @Test
    void queryAdvanced_logsJsonBodiesIndentedWhenDebugIsEnabled() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query/advanced"))
                .andRespond(withSuccess(
                        "{\"Results\":[{\"Identifier\":\"pi-1\"}],\"ReturnedResults\":1}", MediaType.APPLICATION_JSON));

        Logged<ColecticaAdvancedResponse> logged =
                withDebugLogs(() -> f.client.queryAdvanced(List.of(PHYSICAL_INSTANCE_TYPE)));

        assertThat(logged.messages())
                .anyMatch(message -> message.lines().anyMatch(line -> line.startsWith("  \"Results\""))
                        && message.lines().anyMatch(line -> line.startsWith("  \"itemTypes\"")));
    }

    @Test
    void queryAdvanced_logsRequestBodySentToColecticaWhenDebugIsEnabled() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query/advanced"))
                .andRespond(withSuccess("{\"Results\":[],\"ReturnedResults\":0}", MediaType.APPLICATION_JSON));

        Logged<ColecticaAdvancedResponse> logged =
                withDebugLogs(() -> f.client.queryAdvanced(List.of(PHYSICAL_INSTANCE_TYPE)));

        assertThat(logged.messages())
                .anyMatch(message -> message.contains("resultsIncludeAll") && message.contains(PHYSICAL_INSTANCE_TYPE));
    }

    @Test
    void getDdiSet_logsNonJsonBodyAsIsAndStillReturnsItWhenDebugIsEnabled() {
        String xml = "<ddi:DDIInstance><r:ID>pi-1</r:ID></ddi:DDIInstance>";
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "ddiset/fr.insee/pi-1"))
                .andRespond(withSuccess(xml, MediaType.APPLICATION_XML));

        Logged<byte[]> logged = withDebugLogs(() -> f.client.getDdiSet("fr.insee", "pi-1"));

        assertThat(new String(logged.result(), StandardCharsets.UTF_8)).isEqualTo(xml);
        assertThat(logged.messages()).anyMatch(message -> message.contains(xml));
    }

    private record Logged<T>(T result, List<String> messages) {}

    /** Runs {@code action} with the client's logger at DEBUG and returns what it logged. */
    private static <T> Logged<T> withDebugLogs(Supplier<T> action) {
        Logger logger = (Logger) LoggerFactory.getLogger(ColecticaClient.class);
        Level previousLevel = logger.getLevel();
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        logger.setLevel(Level.DEBUG);
        try {
            T result = action.get();
            return new Logged<>(
                    result,
                    appender.list.stream()
                            .map(ILoggingEvent::getFormattedMessage)
                            .toList());
        } finally {
            logger.detachAppender(appender);
            logger.setLevel(previousLevel);
        }
    }

    @Test
    void getDescriptions_postsIdentifiersAndMapsItems() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "item/_getList"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andExpect(jsonPath("$.identifiers[0].identifier").value("pi-1"))
                .andRespond(withSuccess(
                        "[{\"Identifier\":\"pi-1\",\"AgencyId\":\"fr.insee\",\"Version\":1,\"Item\":\"<x/>\","
                                + "\"IsPublished\":true,\"IsDeprecated\":false,\"IsProvisional\":false}]",
                        MediaType.APPLICATION_JSON));

        ColecticaItemResponse[] items =
                f.client.getDescriptions(List.of(new GetDescriptionsRequest.IdentifierRef("fr.insee", "pi-1", 1)));

        f.server.verify();
        assertThat(items).hasSize(1);
        assertThat(items[0].identifier()).isEqualTo("pi-1");
        assertThat(items[0].item()).isEqualTo("<x/>");
    }

    @Test
    void getItem_getsUrlEncodedItemWithOptionalVersion() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "item/fr.insee/pi-1/2"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andRespond(withSuccess(
                        "{\"Identifier\":\"pi-1\",\"AgencyId\":\"fr.insee\",\"Version\":2,"
                                + "\"IsPublished\":true,\"IsDeprecated\":false,\"IsProvisional\":false}",
                        MediaType.APPLICATION_JSON));

        ColecticaItemResponse item = f.client.getItem("fr.insee", "pi-1", "2");

        f.server.verify();
        assertThat(item.identifier()).isEqualTo("pi-1");
        assertThat(item.version()).isEqualTo(2);
    }

    @Test
    void getSet_getsSetReferencesWithoutVersion() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "set/fr.insee/su-1"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andRespond(withSuccess(
                        "[{\"Item1\":\"lp-1\",\"Item2\":1,\"Item3\":\"fr.insee\"}]", MediaType.APPLICATION_JSON));

        ColecticaSetItem[] set = f.client.getSet("fr.insee", "su-1", null);

        f.server.verify();
        assertThat(set).hasSize(1);
        assertThat(set[0].identifier()).isEqualTo("lp-1");
    }

    @Test
    void getLatestItems_postsVersionlessReferencesAndMapsLatestItems() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "item/_getListLatest"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andExpect(jsonPath("$.Identifiers[0].AgencyId").value("fr.insee"))
                .andExpect(jsonPath("$.Identifiers[0].Identifier").value("var-1"))
                .andRespond(withSuccess(
                        "[{\"Identifier\":\"var-1\",\"AgencyId\":\"fr.insee\",\"Version\":4,\"Item\":\"<x/>\","
                                + "\"IsPublished\":false,\"IsDeprecated\":false,\"IsProvisional\":false}]",
                        MediaType.APPLICATION_JSON));

        ColecticaItemResponse[] items = f.client.getLatestItems(List.of(new ItemReference("fr.insee", "var-1")));

        f.server.verify();
        assertThat(items).hasSize(1);
        assertThat(items[0].identifier()).isEqualTo("var-1");
        assertThat(items[0].version()).isEqualTo(4);
    }

    @Test
    void getLatestVersionNumbers_postsReferencesAndDropsTheNullEntriesOfUnknownItems() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "item/_getLatestVersionNumbers"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andExpect(jsonPath("$.Identifiers[0].Identifier").value("cl-1"))
                .andExpect(jsonPath("$.Identifiers[1].Identifier").value("unknown"))
                .andRespond(withSuccess(
                        "[{\"Item1\":\"cl-1\",\"Item2\":4,\"Item3\":\"fr.insee\"},null]", MediaType.APPLICATION_JSON));

        List<ColecticaSetItem> versions = f.client.getLatestVersionNumbers(
                List.of(new ItemReference("fr.insee", "cl-1"), new ItemReference("fr.insee", "unknown")));

        f.server.verify();
        assertThat(versions).containsExactly(new ColecticaSetItem("cl-1", 4, "fr.insee"));
    }

    @Test
    void querySet_postsRootItemWithItemTypesFacetAndMapsTypedReferences() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query/set"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andExpect(jsonPath("$.RootItem.AgencyId").value("fr.insee"))
                .andExpect(jsonPath("$.RootItem.Identifier").value("pi-1"))
                .andExpect(jsonPath("$.RootItem.Version").value(3))
                .andExpect(jsonPath("$.Facet.ItemTypes[0]").value(PHYSICAL_INSTANCE_TYPE))
                .andExpect(jsonPath("$.Facet.ReverseTraversal").value(false))
                .andRespond(withSuccess(
                        "[{\"Item1\":{\"Item1\":\"pi-1\",\"Item2\":3,\"Item3\":\"fr.insee\"},\"Item2\":\""
                                + PHYSICAL_INSTANCE_TYPE + "\"}]",
                        MediaType.APPLICATION_JSON));

        ColecticaTypedSetItem[] set =
                f.client.querySet(new ColecticaSetItem("pi-1", 3, "fr.insee"), List.of(PHYSICAL_INSTANCE_TYPE));

        f.server.verify();
        assertThat(set)
                .containsExactly(
                        new ColecticaTypedSetItem(new ColecticaSetItem("pi-1", 3, "fr.insee"), PHYSICAL_INSTANCE_TYPE));
    }

    @Test
    void getDdiSet_returnsRawBytes() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "ddiset/fr.insee/g-1"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andRespond(withSuccess(
                        "<FragmentInstance/>".getBytes(StandardCharsets.UTF_8), MediaType.APPLICATION_OCTET_STREAM));

        byte[] bytes = f.client.getDdiSet("fr.insee", "g-1");

        f.server.verify();
        assertThat(new String(bytes, StandardCharsets.UTF_8)).isEqualTo("<FragmentInstance/>");
    }

    @Test
    void createOrUpdateItems_postsRequestToItemEndpoint() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "item"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andExpect(jsonPath("$.Items[0].Identifier").value("pi-1"))
                .andExpect(jsonPath("$.options.namedOptions[0]").value("RegisterOrReplace"))
                .andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));

        ColecticaItemResponse item =
                new ColecticaItemResponse("type", "fr.insee", 1, "pi-1", "<x/>", null, null, false, false, false, null);
        String response = f.client.createOrUpdateItems(new ColecticaCreateItemRequest(List.of(item)));

        f.server.verify();
        assertThat(response).isEqualTo("ok");
    }

    @Test
    void updateItemState_postsStateToUpdateStateEndpoint() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "item/_updateState"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andExpect(jsonPath("$.state").value(true))
                .andExpect(jsonPath("$.ids[0].identifier").value("g-1"))
                .andRespond(withSuccess("ok", MediaType.TEXT_PLAIN));

        UpdateItemStateRequest request = new UpdateItemStateRequest(
                List.of(new UpdateItemStateRequest.ItemIdentifier("fr.insee", "g-1", 1)), true, true);
        String response = f.client.updateItemState(request);

        f.server.verify();
        assertThat(response).isEqualTo("ok");
    }

    @Test
    void findRelatedDescriptions_postsFilteredQueryAndMapsResponse() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query/relationship/bysubject/descriptions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andExpect(jsonPath("$.itemTypes[0]").value(LOGICAL_PRODUCT_TYPE))
                .andExpect(jsonPath("$.targetItem.identifier").value("su-1"))
                .andExpect(jsonPath("$.targetItem.version").doesNotExist())
                .andExpect(jsonPath("$.useDistinctTargetItem").doesNotExist())
                .andRespond(withSuccess(
                        "[{\"AgencyId\":\"fr.insee\",\"Identifier\":\"lp-1\"}]", MediaType.APPLICATION_JSON));

        List<ItemReference> result = f.client.findRelatedDescriptions(
                RelationshipDirection.BY_SUBJECT, new ItemReference("fr.insee", "su-1"), List.of(LOGICAL_PRODUCT_TYPE));

        f.server.verify();
        assertThat(result).containsExactly(new ItemReference("fr.insee", "lp-1"));
    }

    @Test
    void findRelatedDescriptions_restrictsTheQueryToTheGivenVersionOfTheTarget() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query/relationship/bysubject/descriptions"))
                .andExpect(jsonPath("$.targetItem.identifier").value("su-1"))
                .andExpect(jsonPath("$.targetItem.version").value(3))
                .andExpect(jsonPath("$.useDistinctTargetItem").value(true))
                .andRespond(withSuccess(
                        "[{\"AgencyId\":\"fr.insee\",\"Identifier\":\"pi-1\"}]", MediaType.APPLICATION_JSON));

        List<ItemReference> result = f.client.findRelatedDescriptions(
                RelationshipDirection.BY_SUBJECT,
                new ItemReference("fr.insee", "su-1"),
                3,
                List.of(LOGICAL_PRODUCT_TYPE));

        f.server.verify();
        assertThat(result).containsExactly(new ItemReference("fr.insee", "pi-1"));
    }

    @Test
    void findRelatedItems_restrictsTheQueryToTheGivenVersionOfTheTarget() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query/relationship/bysubject/descriptions"))
                .andExpect(jsonPath("$.targetItem.identifier").value("g-1"))
                .andExpect(jsonPath("$.targetItem.version").value(2))
                .andExpect(jsonPath("$.useDistinctTargetItem").value(true))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        List<ColecticaItem> result = f.client.findRelatedItems(
                RelationshipDirection.BY_SUBJECT,
                new ItemReference("fr.insee", "g-1"),
                2,
                List.of(LOGICAL_PRODUCT_TYPE));

        f.server.verify();
        assertThat(result).isEmpty();
    }

    @Test
    void findRelatedItems_postsFilteredQueryAndMapsLabelsFromDescriptions() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query/relationship/byobject/descriptions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer " + TOKEN))
                .andExpect(jsonPath("$.itemTypes[0]").value(LOGICAL_PRODUCT_TYPE))
                .andExpect(jsonPath("$.targetItem.identifier").value("cl-1"))
                .andRespond(withSuccess(
                        "[{\"AgencyId\":\"fr.insee\",\"Identifier\":\"var-1\","
                                + "\"ItemName\":{\"fr-FR\":\"Sexe\"},\"Label\":{\"fr-FR\":\"Sexe label\"}}]",
                        MediaType.APPLICATION_JSON));

        List<ColecticaItem> result = f.client.findRelatedItems(
                RelationshipDirection.BY_OBJECT, new ItemReference("fr.insee", "cl-1"), List.of(LOGICAL_PRODUCT_TYPE));

        f.server.verify();
        assertThat(result).hasSize(1);
        assertThat(result.get(0).agencyId()).isEqualTo("fr.insee");
        assertThat(result.get(0).identifier()).isEqualTo("var-1");
        assertThat(result.get(0).itemName()).containsEntry("fr-FR", "Sexe");
    }

    @Test
    void findRelatedItems_returnsEmptyListWhenNoRelatedItem() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query/relationship/byobject/descriptions"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        List<ColecticaItem> result = f.client.findRelatedItems(
                RelationshipDirection.BY_OBJECT,
                new ItemReference("fr.insee", "cl-empty"),
                List.of(LOGICAL_PRODUCT_TYPE));

        f.server.verify();
        assertThat(result).isEmpty();
    }

    @Test
    void findRelatedItems_skipsNullEntriesReturnedByColectica() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query/relationship/bysubject/descriptions"))
                .andRespond(withSuccess(
                        "[null,{\"AgencyId\":\"fr.insee\",\"Identifier\":\"su-1\"}]", MediaType.APPLICATION_JSON));

        List<ColecticaItem> result = f.client.findRelatedItems(
                RelationshipDirection.BY_SUBJECT,
                new ItemReference("fr.insee", "group-1"),
                List.of(LOGICAL_PRODUCT_TYPE));

        assertThat(result).extracting(ColecticaItem::identifier).containsExactly("su-1");
    }

    @Test
    void findRelatedDescriptions_skipsNullEntriesReturnedByColectica() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query/relationship/bysubject/descriptions"))
                .andRespond(withSuccess(
                        "[null,{\"AgencyId\":\"fr.insee\",\"Identifier\":\"lp-1\"}]", MediaType.APPLICATION_JSON));

        List<ItemReference> result = f.client.findRelatedDescriptions(
                RelationshipDirection.BY_SUBJECT, new ItemReference("fr.insee", "su-1"), List.of(LOGICAL_PRODUCT_TYPE));

        assertThat(result).containsExactly(new ItemReference("fr.insee", "lp-1"));
    }

    @Test
    void findRelatedDescriptions_returnsEmptyListWhenNoRelatedItem() {
        Fixture f = newFixture();
        f.server
                .expect(requestTo(BASE_API_URL + "_query/relationship/bysubject/descriptions"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        List<ItemReference> result = f.client.findRelatedDescriptions(
                RelationshipDirection.BY_SUBJECT,
                new ItemReference("fr.insee", "su-empty"),
                List.of(LOGICAL_PRODUCT_TYPE));

        assertThat(result).isEmpty();
    }

    // --- authentication / token management ---

    @Test
    void userPassword_obtainsTokenFromCreateTokenThenCallsApi() {
        Fixture f = newFixture(new ColecticaCredentials.UserPassword("user", "secret"));

        f.server
                .expect(requestTo(BASE_SERVER_URL + "/token/createtoken"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.username").value("user"))
                .andExpect(jsonPath("$.password").value("secret"))
                .andRespond(withSuccess("{\"access_token\":\"jwt-abc\"}", MediaType.APPLICATION_JSON));
        expectEmptyQuery(f.server, "jwt-abc");

        f.client.query(List.of(LOGICAL_PRODUCT_TYPE));

        f.server.verify();
    }

    @Test
    void userPassword_neverLogsTheTokenResponseEvenWhenDebugIsEnabled() {
        Fixture f = newFixture(new ColecticaCredentials.UserPassword("user", "secret"));
        f.server
                .expect(requestTo(BASE_SERVER_URL + "/token/createtoken"))
                .andRespond(withSuccess("{\"access_token\":\"jwt-abc\"}", MediaType.APPLICATION_JSON));
        f.server
                .expect(requestTo(BASE_API_URL + "_query"))
                .andRespond(withSuccess(
                        "{\"TotalResults\":0,\"ReturnedResults\":0,\"Results\":[]}", MediaType.APPLICATION_JSON));

        Logged<ColecticaResponse> logged = withDebugLogs(() -> f.client.query(List.of(LOGICAL_PRODUCT_TYPE)));

        assertThat(logged.messages())
                .isNotEmpty()
                .noneMatch(message -> message.contains("jwt-abc"))
                .noneMatch(message -> message.contains("secret"));
    }

    @Test
    void userPassword_reauthenticatesAndRetriesOnceOnUnauthorized() {
        Fixture f = newFixture(new ColecticaCredentials.UserPassword("user", "secret"));

        // 1) initial token
        expectTokenIssued(f.server, "expired");
        // 2) API call rejected with the expired token
        expectUnauthorizedQuery(f.server, "expired");
        // 3) re-authentication
        expectTokenIssued(f.server, "fresh");
        // 4) retry succeeds with the fresh token
        expectEmptyQuery(f.server, "fresh");

        ColecticaResponse response = f.client.query(List.of(LOGICAL_PRODUCT_TYPE));

        f.server.verify();
        assertThat(response).isNotNull();
    }

    @Test
    void userPassword_cachesTokenAcrossCalls() {
        Fixture f = newFixture(new ColecticaCredentials.UserPassword("user", "secret"));

        expectTokenIssued(f.server, "jwt-abc");
        expectEmptyQuery(f.server, "jwt-abc");
        expectEmptyQuery(f.server, "jwt-abc");

        f.client.query(List.of(LOGICAL_PRODUCT_TYPE));
        f.client.query(List.of(LOGICAL_PRODUCT_TYPE));

        // Only ONE /token/createtoken across the two API calls.
        f.server.verify();
    }

    @Test
    void bearerTokenSupplier_isQueriedPerCallAndRefreshedOnUnauthorized() {
        AtomicInteger calls = new AtomicInteger();
        Supplier<String> supplier = () -> "tok-" + calls.incrementAndGet();
        Fixture f = newFixture(new ColecticaCredentials.BearerToken(supplier));

        expectUnauthorizedQuery(f.server, "tok-1");
        expectEmptyQuery(f.server, "tok-2");

        f.client.query(List.of(LOGICAL_PRODUCT_TYPE));

        f.server.verify();
        assertThat(calls.get()).isEqualTo(2);
    }

    @Test
    void bearerToken_runsInvalidateHookOnUnauthorizedSoSupplierIssuesFreshToken() {
        // Models a caching supplier: the same token is returned until onInvalidate() is run.
        AtomicInteger version = new AtomicInteger(1);
        AtomicInteger invalidations = new AtomicInteger();
        Supplier<String> supplier = () -> "tok-" + version.get();
        Runnable onInvalidate = () -> {
            invalidations.incrementAndGet();
            version.incrementAndGet();
        };
        Fixture f = newFixture(new ColecticaCredentials.BearerToken(supplier, onInvalidate));

        expectUnauthorizedQuery(f.server, "tok-1");
        expectEmptyQuery(f.server, "tok-2");

        f.client.query(List.of(LOGICAL_PRODUCT_TYPE));

        f.server.verify();
        assertThat(invalidations.get()).isEqualTo(1);
    }
}
