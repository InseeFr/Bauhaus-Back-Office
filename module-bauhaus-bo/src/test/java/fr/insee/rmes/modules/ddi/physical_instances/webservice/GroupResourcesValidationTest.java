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
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Group;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangString;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.GroupService;
import fr.insee.rmes.modules.users.domain.port.clientside.UserService;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        value = GroupResources.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = LogRequestFilter.class),
        excludeAutoConfiguration = OAuth2ResourceServerAutoConfiguration.class)
@AutoConfigureMockMvc(addFilters = false)
class GroupResourcesValidationTest {

    @MockitoBean
    private GroupService groupService;

    @MockitoBean
    private DDIService ddiService;

    @MockitoBean
    private UserService userService;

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

    private static JSONObject validGroup() {
        return new JSONObject()
                .put("$type", "Group")
                .put("VersionDate", new JSONObject().put("DateTime", "2026-12-17T10:00:00Z"))
                .put("URN", "urn:ddi:fr.insee:group-1:2")
                .put("Agency", "fr.insee")
                .put("ID", "group-1")
                .put("Version", "2")
                .put("VersionResponsibility", "bauhaus")
                .put(
                        "Citation",
                        new JSONObject()
                                .put("Title", langStrings("Enquête Emploi"))
                                .put("AlternateTitle", langStrings("EEC"))
                                .put("DublinCoreDescription", langStrings("Description")))
                .put("StudyUnitReference", new JSONArray().put(reference("StudyUnit", "su-1")))
                .put("seriesIris", new JSONArray().put("http://id.insee.fr/operations/serie/s1001"))
                .put("typeOfGroup", "insee:StatisticalOperationSeries")
                .put("LogicalProductReference", new JSONArray().put(reference("LogicalProduct", "lp-1")));
    }

    @ParameterizedTest(name = "{0} absent")
    @CsvSource({"ID, id", "Agency, agency", "Version, version"})
    void post_group_without_a_mandatory_field_returns_bad_request(String key, String field) throws Exception {
        JSONObject group = validGroup();
        group.remove(key);

        mockMvc.perform(post("/ddi/groups")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(group.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value(field));

        verify(groupService, never()).createOrUpdate(any());
    }

    @ParameterizedTest(name = "{0} blanc")
    @CsvSource({"ID, id", "Agency, agency"})
    void post_group_with_a_blank_identity_field_returns_bad_request(String key, String field) throws Exception {
        mockMvc.perform(post("/ddi/groups")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validGroup().put(key, " ").toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value(field));

        verify(groupService, never()).createOrUpdate(any());
    }

    @Test
    void post_group_with_a_non_numeric_version_returns_bad_request() throws Exception {
        mockMvc.perform(post("/ddi/groups")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validGroup().put("Version", "v1").toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("version"));

        verify(groupService, never()).createOrUpdate(any());
    }

    @Test
    void post_group_hands_every_field_of_the_body_to_the_service() throws Exception {
        mockMvc.perform(post("/ddi/groups")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validGroup().toString()))
                .andExpect(status().isCreated());

        ArgumentCaptor<Ddi4Group> captor = ArgumentCaptor.forClass(Ddi4Group.class);
        verify(groupService).createOrUpdate(captor.capture());
        assertThat(captor.getValue())
                .isEqualTo(new Ddi4Group(
                        "Group",
                        CogsDate.ofDateTime("2026-12-17T10:00:00Z"),
                        "urn:ddi:fr.insee:group-1:2",
                        "fr.insee",
                        "group-1",
                        "2",
                        "bauhaus",
                        new Citation(
                                List.of(new LangString("fr-FR", "Enquête Emploi")),
                                List.of(new LangString("fr-FR", "EEC")),
                                List.of(new LangString("fr-FR", "Description"))),
                        List.of(new Reference("StudyUnit", "urn:ddi:fr.insee:su-1:1", "fr.insee", "su-1", "1")),
                        List.of("http://id.insee.fr/operations/serie/s1001"),
                        "insee:StatisticalOperationSeries",
                        List.of(new Reference("LogicalProduct", "urn:ddi:fr.insee:lp-1:1", "fr.insee", "lp-1", "1"))));
    }
}
