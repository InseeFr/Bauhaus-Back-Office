package fr.insee.rmes.modules.ddi.physical_instances.webservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fr.insee.rmes.modules.commons.configuration.LogRequestFilter;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Citation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CogsDate;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangString;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.StudyUnitService;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        value = StudyUnitResources.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = LogRequestFilter.class),
        excludeAutoConfiguration = OAuth2ResourceServerAutoConfiguration.class)
@AutoConfigureMockMvc(addFilters = false)
@TestPropertySource(properties = "fr.insee.rmes.bauhaus.modules.ddi.enabled=true")
class StudyUnitResourcesValidationTest {

    @MockitoBean
    private StudyUnitService studyUnitService;

    @MockitoBean
    private DDIService ddiService;

    @Autowired
    MockMvc mockMvc;

    private static JSONArray langStrings(String value) {
        return new JSONArray().put(new JSONObject().put("@language", "fr-FR").put("@value", value));
    }

    private static JSONObject reference(String type, String id) {
        return new JSONObject()
                .put("$type", type)
                .put("URN", "urn:ddi:fr.insee:" + id + ":1")
                .put("Agency", "fr.insee")
                .put("ID", id)
                .put("Version", "1");
    }

    private static JSONObject validStudyUnit() {
        return new JSONObject()
                .put("$type", "StudyUnit")
                .put("VersionDate", new JSONObject().put("DateTime", "2026-12-17T10:00:00Z"))
                .put("URN", "urn:ddi:fr.insee:su-1:3")
                .put("Agency", "fr.insee")
                .put("ID", "su-1")
                .put("Version", "3")
                .put(
                        "Citation",
                        new JSONObject()
                                .put("Title", langStrings("Enquête Emploi 2026"))
                                .put("AlternateTitle", langStrings("EEC 2026"))
                                .put("DublinCoreDescription", langStrings("Description")))
                .put("operationIri", "http://id.insee.fr/operations/operation/op1")
                .put("PhysicalInstanceReference", new JSONArray().put(reference("PhysicalInstance", "pi-1")))
                .put("LogicalProductReference", new JSONArray().put(reference("LogicalProduct", "lp-1")))
                .put("VersionResponsibility", "bauhaus");
    }

    @ParameterizedTest(name = "{0} absent")
    @CsvSource({"ID, id", "Agency, agency", "Version, version"})
    void post_study_unit_without_a_mandatory_field_returns_bad_request(String key, String field) throws Exception {
        JSONObject studyUnit = validStudyUnit();
        studyUnit.remove(key);

        mockMvc.perform(post("/ddi/study-units")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(studyUnit.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value(field));

        verify(studyUnitService, never()).createOrUpdate(any());
    }

    @ParameterizedTest(name = "{0} blanc")
    @CsvSource({"ID, id", "Agency, agency"})
    void post_study_unit_with_a_blank_identity_field_returns_bad_request(String key, String field) throws Exception {
        mockMvc.perform(post("/ddi/study-units")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validStudyUnit().put(key, " ").toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value(field));

        verify(studyUnitService, never()).createOrUpdate(any());
    }

    @Test
    void post_study_unit_with_a_non_numeric_version_returns_bad_request() throws Exception {
        mockMvc.perform(post("/ddi/study-units")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validStudyUnit().put("Version", "v1").toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("version"));

        verify(studyUnitService, never()).createOrUpdate(any());
    }

    @Test
    void post_study_unit_hands_every_field_of_the_body_to_the_service() throws Exception {
        mockMvc.perform(post("/ddi/study-units")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validStudyUnit().toString()))
                .andExpect(status().isCreated());

        ArgumentCaptor<Ddi4StudyUnit> captor = ArgumentCaptor.forClass(Ddi4StudyUnit.class);
        verify(studyUnitService).createOrUpdate(captor.capture());
        assertThat(captor.getValue())
                .isEqualTo(new Ddi4StudyUnit(
                        "StudyUnit",
                        CogsDate.ofDateTime("2026-12-17T10:00:00Z"),
                        "urn:ddi:fr.insee:su-1:3",
                        "fr.insee",
                        "su-1",
                        "3",
                        new Citation(
                                List.of(new LangString("fr-FR", "Enquête Emploi 2026")),
                                List.of(new LangString("fr-FR", "EEC 2026")),
                                List.of(new LangString("fr-FR", "Description"))),
                        "http://id.insee.fr/operations/operation/op1",
                        List.of(new Reference("PhysicalInstance", "urn:ddi:fr.insee:pi-1:1", "fr.insee", "pi-1", "1")),
                        List.of(new Reference("LogicalProduct", "urn:ddi:fr.insee:lp-1:1", "fr.insee", "lp-1", "1")),
                        "bauhaus"));
    }
}
