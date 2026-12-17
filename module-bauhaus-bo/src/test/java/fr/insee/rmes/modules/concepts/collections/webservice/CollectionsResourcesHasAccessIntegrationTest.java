package fr.insee.rmes.modules.concepts.collections.webservice;

import static fr.insee.rmes.integration.authorizations.TokenForTestsConfiguration.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fr.insee.rmes.config.auth.UserAuthTestConfiguration;
import fr.insee.rmes.integration.AbstractResourcesEnvProd;
import fr.insee.rmes.modules.commons.configuration.LogRequestFilter;
import fr.insee.rmes.modules.concepts.collections.domain.exceptions.CollectionsFetchException;
import fr.insee.rmes.modules.concepts.collections.domain.exceptions.CollectionsSaveException;
import fr.insee.rmes.modules.concepts.collections.domain.model.CollectionExport;
import fr.insee.rmes.modules.concepts.collections.domain.model.CollectionId;
import fr.insee.rmes.modules.concepts.collections.domain.port.clientside.CollectionsService;
import fr.insee.rmes.modules.concepts.concept.domain.model.ConceptExportSizes;
import fr.insee.rmes.modules.users.domain.exceptions.MissingUserInformationException;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(
        controllers = CollectionsResources.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = LogRequestFilter.class),
        properties = {"fr.insee.rmes.bauhaus.modules.concepts.enabled=true", "fr.insee.rmes.bauhaus.extensions=pdf,odt"
        })
@Import({CollectionsResources.class, UserAuthTestConfiguration.class})
class CollectionsResourcesHasAccessIntegrationTest extends AbstractResourcesEnvProd {

    @Configuration
    @EnableMethodSecurity(securedEnabled = true)
    static class TestSecurityConfiguration {
        // Configuration minimale pour activer method security
    }

    @MockitoBean
    private CollectionsService collectionsService;

    String collectionId = "collection123";

    @MethodSource("provideCollectionData")
    @ParameterizedTest
    void getAllCollections(Integer code, boolean hasAccessReturn)
            throws Exception, CollectionsFetchException, MissingUserInformationException {
        givenAccess(hasAccessReturn);
        when(collectionsService.getAllCollections()).thenReturn(Collections.emptyList());

        performJsonRequest(get("/concepts/collections"), code);
    }

    @MethodSource("provideCollectionData")
    @ParameterizedTest
    void getCollectionById(Integer code, boolean hasAccessReturn)
            throws Exception, CollectionsFetchException, MissingUserInformationException {
        givenAccess(hasAccessReturn);
        when(collectionsService.getCollection(any())).thenReturn(Optional.empty());

        performJsonRequest(get("/concepts/collections/" + collectionId), code == 200 ? 404 : code);
    }

    @MethodSource("providePostCollectionData")
    @ParameterizedTest
    void createCollection(Integer code, boolean hasAccessReturn)
            throws Exception, CollectionsSaveException, CollectionsFetchException, MissingUserInformationException {
        when(checker.hasCreateAccess(any(), any(), any())).thenReturn(hasAccessReturn);
        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());
        when(collectionsService.createCollection(any())).thenReturn(new CollectionId("1"));
        var request = post("/concepts/collections")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_PLAIN_VALUE)
                .content(
                        "{\"id\": \"Collection-1\", \"creator\": \"creator\", \"contributor\": \"contributor\", \"labels\": [{\"value\": \"value\", \"lang\": \"fr\"}], \"descriptions\": [], \"conceptsIdentifiers\": []}");
        performAuthenticated(request, code);
    }

    /**
     * Une collection n'existe pas encore à sa création : le contrôle par timbre porte sur son
     * gestionnaire posté ({@code dc:contributor}), que l'utilisateur doit compter parmi ses
     * organisations.
     */
    @Test
    void create_collection_checks_the_creation_access_on_the_posted_contributor()
            throws Exception, CollectionsSaveException, CollectionsFetchException, MissingUserInformationException {
        when(checker.hasCreateAccess(eq("CONCEPT_COLLECTION"), eq(List.of("DG75-L201")), any()))
                .thenReturn(true);
        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());
        when(collectionsService.createCollection(any())).thenReturn(new CollectionId("1"));
        var request = post("/concepts/collections")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.TEXT_PLAIN_VALUE)
                .content(
                        "{\"id\": \"Collection-1\", \"creator\": \"DG75-G401\", \"contributor\": \"DG75-L201\", \"labels\": [{\"value\": \"value\", \"lang\": \"fr\"}], \"descriptions\": [], \"conceptsIdentifiers\": []}");
        performAuthenticated(request, 201);
    }

    @MethodSource("provideCollectionData")
    @ParameterizedTest
    void updateCollection(Integer code, boolean hasAccessReturn)
            throws Exception, MissingUserInformationException, CollectionsSaveException {
        givenAccess(hasAccessReturn);
        doNothing().when(collectionsService).update(any());
        performJsonRequest(put("/concepts/collections/" + collectionId).content("""
                        {"id": "%s", "labels": [{"value":"value", "lang": "fr"}], "descriptions": [], "creator": "HIE", "conceptsIdentifiers": []}
                        """.formatted(collectionId)), code);
    }

    @MethodSource("providePublishCollectionData")
    @ParameterizedTest
    void publishCollection(Integer code, boolean hasAccessReturn)
            throws Exception, MissingUserInformationException, CollectionsFetchException, CollectionsSaveException {
        givenAccess(hasAccessReturn);
        doNothing().when(collectionsService).publishCollections(any());

        performJsonRequest(
                put("/concepts/collections/" + collectionId + "/validate").content("[\"" + collectionId + "\"]"), code);
    }

    @MethodSource("provideExportCollectionData")
    @ParameterizedTest
    void exportCollection(Integer code, boolean hasAccessReturn)
            throws Exception, MissingUserInformationException, CollectionsFetchException {
        givenAccess(hasAccessReturn);
        when(collectionsService.exportCollection(any()))
                .thenReturn(new CollectionExport(
                        "file.odt", new byte[] {'P', 'K'}, MediaType.APPLICATION_OCTET_STREAM_VALUE));

        var request =
                get("/concepts/collections/" + collectionId + "/export").accept(MediaType.APPLICATION_OCTET_STREAM);
        performAuthenticated(request, code);
    }

    @MethodSource("provideCollectionData")
    @ParameterizedTest
    void getDashboard(Integer code, boolean hasAccessReturn)
            throws Exception, CollectionsFetchException, MissingUserInformationException {
        givenAccess(hasAccessReturn);
        when(collectionsService.getDashboard()).thenReturn(List.of());

        performJsonRequest(get("/concepts/collections/dashboard"), code);
    }

    @MethodSource("provideCollectionData")
    @ParameterizedTest
    void getToValidate(Integer code, boolean hasAccessReturn)
            throws Exception, CollectionsFetchException, MissingUserInformationException {
        givenAccess(hasAccessReturn);
        when(collectionsService.getToValidate()).thenReturn(List.of());

        performJsonRequest(get("/concepts/collections/toValidate"), code);
    }

    @MethodSource("provideCollectionData")
    @ParameterizedTest
    void getCollectionMembers(Integer code, boolean hasAccessReturn)
            throws Exception, CollectionsFetchException, MissingUserInformationException {
        givenAccess(hasAccessReturn);
        when(collectionsService.getCollectionMembers(any())).thenReturn(List.of());

        performJsonRequest(get("/concepts/collections/" + collectionId + "/members"), code);
    }

    @MethodSource("provideCollectionData")
    @ParameterizedTest
    void estimateExportSizes(Integer code, boolean hasAccessReturn)
            throws Exception, CollectionsFetchException, MissingUserInformationException {
        givenAccess(hasAccessReturn);
        when(collectionsService.estimateExportSizes(List.of(new CollectionId(collectionId), new CollectionId("other"))))
                .thenReturn(new ConceptExportSizes(1, 2, 3, 4));

        performJsonRequest(get("/concepts/collections/export-sizes/" + collectionId + "_AND_other"), code);
    }

    @Test
    void estimate_export_sizes_returns_the_size_of_each_format_in_bytes()
            throws Exception, CollectionsFetchException, MissingUserInformationException {
        givenAccess(true);
        when(collectionsService.estimateExportSizes(List.of(new CollectionId(collectionId))))
                .thenReturn(new ConceptExportSizes(19_000, 20_000, 21_000, 100_000));

        mvc.perform(get("/concepts/collections/export-sizes/" + collectionId)
                        .accept(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer toto"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"ods": 19000, "odtLg1": 20000, "odtLg2": 21000, "odtWithConcepts": 100000}
                        """));
    }

    private void givenAccess(boolean hasAccessReturn) throws MissingUserInformationException {
        when(checker.hasAccess(any(), any(), any(), any())).thenReturn(hasAccessReturn);
        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());
    }

    private void performJsonRequest(MockHttpServletRequestBuilder request, int expectedStatus) throws Exception {
        performAuthenticated(
                request.contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON), expectedStatus);
    }

    private void performAuthenticated(MockHttpServletRequestBuilder request, int expectedStatus) throws Exception {
        request.header("Authorization", "Bearer toto");
        mvc.perform(request).andExpect(status().is(expectedStatus));
    }

    private static Stream<Arguments> providePostCollectionData() {
        return Stream.of(Arguments.of(201, true), Arguments.of(403, false));
    }

    private static Stream<Arguments> provideCollectionData() {
        return Stream.of(Arguments.of(200, true), Arguments.of(403, false));
    }

    private static Stream<Arguments> providePublishCollectionData() {
        return Stream.of(Arguments.of(204, true), Arguments.of(403, false));
    }

    private static Stream<Arguments> provideExportCollectionData() {
        return Stream.of(Arguments.of(200, true), Arguments.of(403, false));
    }
}
