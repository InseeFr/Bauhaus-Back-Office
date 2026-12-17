package fr.insee.rmes.modules.classifications.nomenclatures.webservice;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.annotation.JsonInclude;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.Classification;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItem;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationItemsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationLevelsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationsService;
import fr.insee.rmes.modules.commons.configuration.LogRequestFilter;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/**
 * Contrat du corps des requêtes de modification d'une nomenclature et d'un de ses postes : un corps
 * sans libellés, avec une URL invalide ou un libellé court sans IRI, est refusé en 400 nommant le
 * champ, avant que le service n'écrive quoi que ce soit. Avant, le service ne vérifiait que la
 * présence des libellés (400 sans champ, valeur blanche acceptée), et le libellé anglais d'une
 * nomenclature n'était pas contrôlé du tout.
 */
@WebMvcTest(
        value = ClassificationsResources.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = LogRequestFilter.class),
        excludeAutoConfiguration = OAuth2ResourceServerAutoConfiguration.class,
        properties = "fr.insee.rmes.bauhaus.modules.classifications.enabled=true")
@AutoConfigureMockMvc(addFilters = false)
class ClassificationsResourcesValidationTest {

    private static final String CLASSIFICATION_REQUIRED_FIELDS_BODY = """
            {"prefLabelLg1": "Nomenclature d'activités française",
             "prefLabelLg2": "French classification of activities"}""";

    private static final String CLASSIFICATION_COMPLETE_BODY = """
            {"prefLabelLg1": "Nomenclature d'activités française",
             "prefLabelLg2": "French classification of activities",
             "altLabelLg1": "NAF",
             "altLabelLg2": "NAF EN",
             "descriptionLg1": "Description",
             "descriptionLg2": "Description EN",
             "changeNoteLg1": "Note de changement",
             "changeNoteLg2": "Change note",
             "changeNoteUriLg1": "http://bauhaus/codes/nafr2/changeNote/fr",
             "changeNoteUriLg2": "http://bauhaus/codes/nafr2/changeNote/en",
             "scopeNoteLg1": "Note de contenu",
             "scopeNoteLg2": "Scope note",
             "scopeNoteUriLg1": "http://bauhaus/codes/nafr2/scopeNote/fr",
             "scopeNoteUriLg2": "http://bauhaus/codes/nafr2/scopeNote/en",
             "idSeries": "nafr",
             "idBefore": "nafr1",
             "idAfter": "nafr3",
             "idVariant": "nafr2bis",
             "disseminationStatus": "http://id.insee.fr/codes/base/statutDiffusion/PublicGenerique",
             "additionalMaterial": "http://bauhaus/documents/naf.pdf",
             "legalMaterial": "http://bauhaus/documents/decret.pdf",
             "homepage": "https://www.insee.fr/fr/information/2406147",
             "creator": "http://bauhaus/organisations/insee/DG75-L201",
             "contributor": "http://bauhaus/organisations/insee/DG57-L201",
             "validationState": "Validated"}""";

    private static final String ITEM_REQUIRED_FIELDS_BODY = """
            {"prefLabelLg1": "Culture de céréales",
             "prefLabelLg2": "Growing of cereals"}""";

    private static final String ITEM_COMPLETE_BODY = """
            {"prefLabelLg1": "Culture de céréales",
             "prefLabelLg2": "Growing of cereals",
             "altLabelLg1": "Céréales",
             "altLabelLg2": "Cereals",
             "broaderURI": "http://bauhaus/codes/nafr2/division/01",
             "altLabels": [{"length": "30",
                            "shortLabelLg1": "Céréales",
                            "shortLabelLg2": "Cereals",
                            "shortLabelUri": "http://bauhaus/codes/nafr2/sousClasse/01.11Z/libelleCourt30"}],
             "definitionLg1": "Définition", "definitionLg1Uri": "http://bauhaus/notes/definition/fr",
             "definitionLg2": "Definition", "definitionLg2Uri": "http://bauhaus/notes/definition/en",
             "scopeNoteLg1": "Note", "scopeNoteLg1Uri": "http://bauhaus/notes/scope/fr",
             "scopeNoteLg2": "Note", "scopeNoteLg2Uri": "http://bauhaus/notes/scope/en",
             "coreContentNoteLg1": "Comprend", "coreContentNoteLg1Uri": "http://bauhaus/notes/core/fr",
             "coreContentNoteLg2": "Includes", "coreContentNoteLg2Uri": "http://bauhaus/notes/core/en",
             "additionalContentNoteLg1": "Comprend aussi",
             "additionalContentNoteLg1Uri": "http://bauhaus/notes/additional/fr",
             "additionalContentNoteLg2": "Also includes",
             "additionalContentNoteLg2Uri": "http://bauhaus/notes/additional/en",
             "exclusionNoteLg1": "Ne comprend pas", "exclusionNoteLg1Uri": "http://bauhaus/notes/exclusion/fr",
             "exclusionNoteLg2": "Excludes", "exclusionNoteLg2Uri": "http://bauhaus/notes/exclusion/en",
             "changeNoteLg1": "Changement", "changeNoteLg1Uri": "http://bauhaus/notes/change/fr",
             "changeNoteLg2": "Change", "changeNoteLg2Uri": "http://bauhaus/notes/change/en",
             "definitionLg1ValidFrom": "2020-01-01", "definitionLg1ValidUntil": "2024-12-31",
             "definitionLg2ValidFrom": "2021-06-01", "definitionLg2ValidUntil": "2025-06-30",
             "scopeNoteLg1ValidFrom": "2020-01-01", "scopeNoteLg1ValidUntil": "2024-12-31",
             "scopeNoteLg2ValidFrom": "2021-06-01", "scopeNoteLg2ValidUntil": "2025-06-30",
             "coreContentNoteLg1ValidFrom": "2020-01-01", "coreContentNoteLg1ValidUntil": "2024-12-31",
             "coreContentNoteLg2ValidFrom": "2021-06-01", "coreContentNoteLg2ValidUntil": "2025-06-30",
             "additionalContentNoteLg1ValidFrom": "2020-01-01", "additionalContentNoteLg1ValidUntil": "2024-12-31",
             "additionalContentNoteLg2ValidFrom": "2021-06-01", "additionalContentNoteLg2ValidUntil": "2025-06-30",
             "exclusionNoteLg1ValidFrom": "2020-01-01", "exclusionNoteLg1ValidUntil": "2024-12-31",
             "exclusionNoteLg2ValidFrom": "2021-06-01", "exclusionNoteLg2ValidUntil": "2025-06-30",
             "changeNoteLg1ValidFrom": "2020-01-01", "changeNoteLg1ValidUntil": "2024-12-31",
             "changeNoteLg2ValidFrom": "2021-06-01", "changeNoteLg2ValidUntil": "2025-06-30"}""";

    @MockitoBean
    ClassificationsService classificationsService;

    @MockitoBean
    ClassificationLevelsService classificationLevelsService;

    @MockitoBean
    ClassificationItemsService classificationItemService;

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .changeDefaultPropertyInclusion(inclusion -> inclusion.withValueInclusion(JsonInclude.Include.NON_NULL))
            .build();

    @Autowired
    MockMvc mockMvc;

    @Test
    void put_classification_when_the_body_is_empty_should_return_bad_request() throws Exception {
        mockMvc.perform(put("/classifications/classification/{id}", "nafr2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field")
                        .value(Matchers.containsInAnyOrder("prefLabelLg1", "prefLabelLg2")));

        verify(classificationsService, never()).updateClassification(any());
    }

    @Test
    void put_classification_when_a_label_is_blank_should_return_bad_request() throws Exception {
        mockMvc.perform(put("/classifications/classification/{id}", "nafr2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLASSIFICATION_REQUIRED_FIELDS_BODY.replace(
                                "\"French classification of activities\"", "\" \"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(Matchers.contains("prefLabelLg2")));

        verify(classificationsService, never()).updateClassification(any());
    }

    @Test
    void put_classification_when_a_link_is_not_an_url_should_return_bad_request() throws Exception {
        mockMvc.perform(put("/classifications/classification/{id}", "nafr2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"prefLabelLg1": "Nomenclature d'activités française",
                                 "prefLabelLg2": "French classification of activities",
                                 "additionalMaterial": "naf.pdf",
                                 "legalMaterial": "décret",
                                 "homepage": "insee.fr"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field")
                        .value(Matchers.containsInAnyOrder("additionalMaterial", "legalMaterial", "homepage")));

        verify(classificationsService, never()).updateClassification(any());
    }

    @Test
    void put_classification_when_a_link_is_empty_should_forward_it() throws Exception {
        // Un lien vidé à l'écran part en chaîne vide : le service ne l'écrit pas.
        mockMvc.perform(put("/classifications/classification/{id}", "nafr2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLASSIFICATION_REQUIRED_FIELDS_BODY.replace("{", "{\"homepage\": \"\",")))
                .andExpect(status().isOk());

        verify(classificationsService).updateClassification(any());
    }

    @Test
    void put_classification_when_the_body_is_not_valid_json_should_return_bad_request() throws Exception {
        mockMvc.perform(put("/classifications/classification/{id}", "nafr2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not json"))
                .andExpect(status().isBadRequest());

        verify(classificationsService, never()).updateClassification(any());
    }

    @Test
    void put_classification_when_the_body_is_complete_should_forward_every_field_to_the_service() throws Exception {
        mockMvc.perform(put("/classifications/classification/{id}", "nafr2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLASSIFICATION_COMPLETE_BODY))
                .andExpect(status().isOk());

        // Le service réécrit la nomenclature à partir du corps : un champ omis ici serait effacé en
        // base. validationState en fait partie : il décide entre « Modifiée » et « Provisoire ».
        ArgumentCaptor<Classification> forwarded = ArgumentCaptor.forClass(Classification.class);
        verify(classificationsService).updateClassification(forwarded.capture());
        JSONAssert.assertEquals(
                withId(CLASSIFICATION_COMPLETE_BODY, "nafr2"),
                MAPPER.writeValueAsString(forwarded.getValue()),
                JSONCompareMode.STRICT);
    }

    @Test
    void put_classification_should_forward_only_the_fields_the_service_writes() throws Exception {
        // Le front renvoie la nomenclature telle qu'il l'a lue (identifiant, dates, libellés des
        // nomenclatures liées...) : rien de cela n'est écrit. L'identifiant vient du chemin.
        mockMvc.perform(put("/classifications/classification/{id}", "nafr2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CLASSIFICATION_REQUIRED_FIELDS_BODY.replace("{", """
                                {"id": "autre", "created": "2026-10-09T10:00:00.000Z",
                                 "seriesLg1": "NAF", "idBeforeLg1": "NAF rév. 1",""")))
                .andExpect(status().isOk());

        ArgumentCaptor<Classification> forwarded = ArgumentCaptor.forClass(Classification.class);
        verify(classificationsService).updateClassification(forwarded.capture());
        JSONAssert.assertEquals(
                withId(CLASSIFICATION_REQUIRED_FIELDS_BODY, "nafr2"),
                MAPPER.writeValueAsString(forwarded.getValue()),
                JSONCompareMode.STRICT);
    }

    @Test
    void put_classification_item_when_the_body_is_empty_should_return_bad_request() throws Exception {
        mockMvc.perform(put("/classifications/classification/{id}/item/{itemId}", "nafr2", "01.11Z")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field")
                        .value(Matchers.containsInAnyOrder("prefLabelLg1", "prefLabelLg2")));

        verify(classificationItemService, never()).updateItem(anyString(), any());
    }

    @Test
    void put_classification_item_when_a_label_is_blank_should_return_bad_request() throws Exception {
        mockMvc.perform(put("/classifications/classification/{id}/item/{itemId}", "nafr2", "01.11Z")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ITEM_REQUIRED_FIELDS_BODY.replace("\"Culture de céréales\"", "\"\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(Matchers.contains("prefLabelLg1")));

        verify(classificationItemService, never()).updateItem(anyString(), any());
    }

    @Test
    void put_classification_item_when_a_short_label_has_no_iri_should_return_bad_request() throws Exception {
        mockMvc.perform(put("/classifications/classification/{id}/item/{itemId}", "nafr2", "01.11Z")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ITEM_REQUIRED_FIELDS_BODY.replace(
                                "{", "{\"altLabels\": [{\"length\": \"30\", \"shortLabelLg1\": \"Céréales\"}],")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field").value(Matchers.contains("altLabels[0].shortLabelUri")));

        verify(classificationItemService, never()).updateItem(anyString(), any());
    }

    @Test
    void put_classification_item_when_the_body_is_complete_should_forward_every_field_to_the_service()
            throws Exception {
        mockMvc.perform(put("/classifications/classification/{id}/item/{itemId}", "nafr2", "01.11Z")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ITEM_COMPLETE_BODY))
                .andExpect(status().isOk());

        ArgumentCaptor<ClassificationItem> forwarded = ArgumentCaptor.forClass(ClassificationItem.class);
        verify(classificationItemService).updateItem(eq("nafr2"), forwarded.capture());
        JSONAssert.assertEquals(
                withId(ITEM_COMPLETE_BODY, "01.11Z"),
                MAPPER.writeValueAsString(forwarded.getValue()),
                JSONCompareMode.STRICT);
    }

    @Test
    void put_classification_item_should_forward_only_the_fields_the_service_writes() throws Exception {
        // Le front renvoie le poste tel qu'il l'a lu : identifiant, poste parent, postes enfants et
        // statut de publication (recalculé par le service à partir de l'état en base) ne sont pas
        // écrits. L'identifiant vient du chemin.
        mockMvc.perform(put("/classifications/classification/{id}/item/{itemId}", "nafr2", "01.11Z")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ITEM_REQUIRED_FIELDS_BODY.replace("{", """
                                {"id": "autre", "idBroader": "01", "classificationId": "nafr2",
                                 "narrowers": [{"id": "01.11Za"}], "validationState": "Validated",""")))
                .andExpect(status().isOk());

        ArgumentCaptor<ClassificationItem> forwarded = ArgumentCaptor.forClass(ClassificationItem.class);
        verify(classificationItemService).updateItem(eq("nafr2"), forwarded.capture());
        JSONAssert.assertEquals(
                withId(ITEM_REQUIRED_FIELDS_BODY, "01.11Z"),
                MAPPER.writeValueAsString(forwarded.getValue()),
                JSONCompareMode.STRICT);
    }

    private static String withId(String body, String id) {
        return body.replaceFirst("\\{", "{\"id\": \"" + id + "\", ");
    }
}
