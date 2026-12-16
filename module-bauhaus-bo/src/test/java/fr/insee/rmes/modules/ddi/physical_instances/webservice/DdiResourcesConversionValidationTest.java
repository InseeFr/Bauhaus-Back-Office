package fr.insee.rmes.modules.ddi.physical_instances.webservice;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fr.insee.rmes.modules.commons.configuration.LogRequestFilter;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausUriBuilder;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDI3toDDI4ConverterService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDI4toDDI3ConverterService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIItemConvertService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.Ddi4SchemaService;
import fr.insee.rmes.modules.users.domain.port.clientside.UserService;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
        value = DdiResources.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = LogRequestFilter.class),
        excludeAutoConfiguration = OAuth2ResourceServerAutoConfiguration.class)
@AutoConfigureMockMvc(addFilters = false)
class DdiResourcesConversionValidationTest {

    @MockitoBean
    private DDIService ddiService;

    @MockitoBean
    private DDI4toDDI3ConverterService ddi4toDdi3ConverterService;

    @MockitoBean
    private DDI3toDDI4ConverterService ddi3toDdi4ConverterService;

    @MockitoBean
    private DDIItemConvertService ddiItemConvertService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private BauhausUriBuilder bauhausUriBuilder;

    @MockitoBean
    private Ddi4SchemaService ddi4SchemaService;

    @Autowired
    MockMvc mockMvc;

    @ParameterizedTest(name = "ddi4-to-ddi3 : {0}")
    @ValueSource(strings = {"{}", "{\"topLevelReferences\": [], \"items\": []}"})
    void convert_ddi4_to_ddi3_without_any_item_returns_bad_request(String body) throws Exception {
        mockMvc.perform(post("/ddi/convert/ddi4-to-ddi3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("body"))
                .andExpect(jsonPath("$.errors[0].message").value("items is required"));

        verify(ddi4toDdi3ConverterService, never()).convertDdi4ToDdi3Xml(any());
    }

    @Test
    void convert_ddi4_to_ddi3_with_an_item_reaches_the_service() throws Exception {
        mockMvc.perform(post("/ddi/convert/ddi4-to-ddi3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items": [{"$type": "Variable", "Agency": "fr.insee", "ID": "v-1", "Version": "1"}]}
                                """))
                .andExpect(status().isOk());

        verify(ddi4toDdi3ConverterService).convertDdi4ToDdi3Xml(any());
    }

    private static JSONObject validDdi3Item() {
        return new JSONObject()
                .put("itemType", "683889c6-f74b-4d5e-92ed-908c0a42bb2d")
                .put("agencyId", "fr.insee")
                .put("version", "1")
                .put("identifier", "v-1")
                .put("item", "<Fragment xmlns=\"ddi:instance:3_3\"/>")
                .put("versionDate", "2026-12-16T00:00:00")
                .put("versionResponsibility", "bauhaus")
                .put("isPublished", false)
                .put("isDeprecated", false)
                .put("isProvisional", false)
                .put("itemFormat", "DC337820-AF3A-4C0B-82F9-CF02535CDE83");
    }

    private static String ddi3Body(Object item) {
        return new JSONObject()
                .put("options", new JSONObject().put("namedOptions", new JSONArray().put("RegisterOrReplace")))
                .put("items", new JSONArray().put(item))
                .toString();
    }

    @ParameterizedTest(name = "ddi3-to-ddi4 : {0} absent")
    @ValueSource(strings = {"itemType", "item"})
    void convert_ddi3_to_ddi4_with_an_item_lacking_a_mandatory_field_returns_bad_request(String field)
            throws Exception {
        JSONObject item = validDdi3Item();
        item.remove(field);

        mockMvc.perform(post("/ddi/convert/ddi3-to-ddi4")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ddi3Body(item)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("items[0]." + field));

        verify(ddi3toDdi4ConverterService, never()).convertDdi3ToDdi4(any(), anyString());
    }

    @Test
    void convert_ddi3_to_ddi4_with_a_null_item_returns_bad_request() throws Exception {
        mockMvc.perform(post("/ddi/convert/ddi3-to-ddi4")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ddi3Body(JSONObject.NULL)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("items[0]"));

        verify(ddi3toDdi4ConverterService, never()).convertDdi3ToDdi4(any(), anyString());
    }

    @Test
    void convert_ddi3_to_ddi4_with_a_valid_item_reaches_the_service() throws Exception {
        mockMvc.perform(post("/ddi/convert/ddi3-to-ddi4")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ddi3Body(validDdi3Item())))
                .andExpect(status().isOk());

        verify(ddi3toDdi4ConverterService).convertDdi3ToDdi4(any(), anyString());
    }
}
