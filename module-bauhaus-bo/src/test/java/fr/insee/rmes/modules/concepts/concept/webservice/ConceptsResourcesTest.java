package fr.insee.rmes.modules.concepts.concept.webservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import fr.insee.rmes.AppSpringBootTest;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.concepts.concept.domain.model.ConceptExportSizes;
import fr.insee.rmes.modules.concepts.concept.domain.model.ConceptForAdvancedSearch;
import fr.insee.rmes.modules.concepts.concept.domain.model.ConceptId;
import fr.insee.rmes.modules.concepts.concept.domain.model.PartialConcept;
import fr.insee.rmes.modules.concepts.concept.webservice.response.ConceptExportSizesResponse;
import fr.insee.rmes.modules.shared_kernel.domain.model.LocalisedLabel;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@ExtendWith(MockitoExtension.class)
@AppSpringBootTest
class ConceptsResourcesTest {

    private static final ConceptRequest CONCEPT = new ConceptRequest(
            "Concept",
            null,
            null,
            null,
            null,
            null,
            "http://id.insee.fr/codes/base/statutDiffusion/Prive",
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null);

    @MockitoBean
    fr.insee.rmes.modules.concepts.legacy.services.ConceptsService legacyConceptsService;

    @MockitoBean
    fr.insee.rmes.modules.concepts.concept.domain.port.clientside.ConceptsService conceptsService;

    private ConceptsResources newController() {
        return new ConceptsResources(legacyConceptsService, conceptsService);
    }

    private JsonNode listedConceptsBody(PartialConcept concept) throws Throwable {
        when(conceptsService.getAllConcepts()).thenReturn(List.of(concept));

        var response = newController().getConcepts();

        return new ObjectMapper().valueToTree(response.getBody());
    }

    @Test
    void shouldExposeTheAlternativeLabelWhenListingConcepts() throws Throwable {
        PartialConcept concept = new PartialConcept(
                new ConceptId("c00001"),
                LocalisedLabel.ofDefaultLanguage("Répertoire des personnes physiques"),
                LocalisedLabel.ofDefaultLanguage("RNIPP"));

        JsonNode body = listedConceptsBody(concept);
        assertThat(body.get(0).get("id").asText()).isEqualTo("c00001");
        assertThat(body.get(0).get("altLabel").asText()).isEqualTo("RNIPP");
    }

    @Test
    void shouldExposeANullAlternativeLabelWhenTheConceptHasNone() throws Throwable {
        PartialConcept concept = new PartialConcept(
                new ConceptId("c00002"), LocalisedLabel.ofDefaultLanguage("Concept sans sigle"), null);

        JsonNode body = listedConceptsBody(concept);
        assertThat(body.get(0).get("altLabel").isNull()).isTrue();
    }

    @Test
    void shouldReturnConceptsSearchWithHateoasLinks() throws RmesException {
        ConceptForAdvancedSearch concept1 = new ConceptForAdvancedSearch(
                "search-1",
                "Search Concept 1",
                "altLabel1",
                "owner1",
                "disseminationStatus1",
                "validationStatus1",
                "definition1",
                "2024-01-01",
                "2024-01-02",
                "true",
                "");
        ConceptForAdvancedSearch concept2 = new ConceptForAdvancedSearch(
                "search-2",
                "Search Concept 2",
                "altLabel2",
                "owner2",
                "disseminationStatus2",
                "validationStatus2",
                "definition2",
                "2024-02-01",
                "2024-02-02",
                "false",
                "");

        when(legacyConceptsService.getConceptsSearch()).thenReturn(List.of(concept1, concept2));

        var response = newController().getConceptsSearch();

        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertNotNull(response.getBody());
        Assertions.assertEquals(2, response.getBody().size());
    }

    @Test
    void shouldReturnResponseWhenGetConceptLinksByID() throws RmesException {
        when(legacyConceptsService.getConceptLinksByID("id mocked")).thenReturn("mocked result");
        Assertions.assertEquals(
                "<200 OK OK,mocked result,[]>",
                newController().getConceptLinksByID("id mocked").toString());
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 784, 10, 2025})
    void shouldReturnResponseWhenGetConceptNotesByID(int conceptVersion) throws RmesException {
        when(legacyConceptsService.getConceptNotesByID("id mocked", conceptVersion))
                .thenReturn("mocked result");
        Assertions.assertEquals(
                "<200 OK OK,mocked result,[]>",
                newController().getConceptNotesByID("id mocked", conceptVersion).toString());
    }

    @Test
    void shouldReturnLocationHeaderWhenCreateConcept() throws RmesException {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/concepts/concept");
        req.setServerName("localhost");
        req.setServerPort(80);
        req.setScheme("http");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));

        when(legacyConceptsService.setConcept(CONCEPT.toLegacyJson())).thenReturn("test-concept-123");

        var response = newController().setConcept(CONCEPT);

        Assertions.assertEquals(HttpStatus.CREATED, response.getStatusCode());
        Assertions.assertEquals("test-concept-123", response.getBody());
        Assertions.assertEquals(
                "/concepts/concept/test-concept-123",
                Objects.requireNonNull(response.getHeaders().getLocation()).getPath());
    }

    @Test
    void shouldReturnResponseWhenSetConceptWithIdAndConcept() throws RmesException {
        doNothing().when(legacyConceptsService).setConcept("mocked id", CONCEPT.toLegacyJson());
        Assertions.assertEquals(
                "<204 NO_CONTENT No Content,[]>",
                newController().setConcept("mocked id", CONCEPT).toString());
    }

    @Test
    void should_estimate_the_size_of_each_export_format_of_the_selected_concepts() throws Throwable {
        when(conceptsService.estimateExportSizes(List.of("c1", "c2")))
                .thenReturn(new ConceptExportSizes(19_000, 20_000, 21_000, 100_000));

        var response = newController().estimateExportSizes("c1_AND_c2");

        assertThat(response).isEqualTo(new ConceptExportSizesResponse(19_000, 20_000, 21_000, 100_000));
    }
}
