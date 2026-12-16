package fr.insee.rmes.modules.ddi.physical_instances.webservice;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausUriBuilder;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.DuplicateDdiValueException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.InvalidReuseVariablesException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.InvalidRolloverException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.MissingSchemeException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.StudyUnitNotFoundException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDI3toDDI4ConverterService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDI4toDDI3ConverterService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIItemConvertService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.Ddi4SchemaService;
import fr.insee.rmes.modules.users.domain.port.clientside.UserService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class DdiExceptionHandlerTest {

    @Mock
    private DDIService ddiService;

    @Mock
    private DDI4toDDI3ConverterService ddi4toDdi3ConverterService;

    @Mock
    private DDI3toDDI4ConverterService ddi3toDdi4ConverterService;

    @Mock
    private DDIItemConvertService ddiItemConvertService;

    @Mock
    private UserService userService;

    @Mock
    private BauhausUriBuilder bauhausUriBuilder;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        DdiResources ddiResources = new DdiResources(
                ddiService,
                ddi4toDdi3ConverterService,
                ddi3toDdi4ConverterService,
                ddiItemConvertService,
                userService,
                bauhausUriBuilder,
                mock(Ddi4SchemaService.class));
        mockMvc = MockMvcBuilders.standaloneSetup(ddiResources)
                .setControllerAdvice(new DdiExceptionHandler())
                .build();
    }

    @Test
    void shouldReturnNotFoundWithMessageWhenStudyUnitIsMissing() throws Exception {
        doThrow(new StudyUnitNotFoundException("No study unit found for physical instance fr.insee/pi-111"))
                .when(ddiService)
                .updateFullPhysicalInstance(eq("fr.insee"), eq("pi-111"), any());

        mockMvc.perform(put("/ddi/physical-instance/fr.insee/pi-111")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items": [{"$type": "PhysicalInstance", "Agency": "fr.insee", "ID": "pi-111", "Version": "1"}]}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No study unit found for physical instance fr.insee/pi-111"))
                .andExpect(jsonPath("$.code").value("DDI_STUDY_UNIT_NOT_FOUND"));
    }

    @Test
    void should_return_bad_request_with_code_when_a_code_value_is_duplicated_in_a_list() throws Exception {
        doThrow(DuplicateDdiValueException.codeValue("fr.insee", "cl-1", "1"))
                .when(ddiService)
                .updateFullPhysicalInstance(eq("fr.insee"), eq("pi-111"), any());

        mockMvc.perform(put("/ddi/physical-instance/fr.insee/pi-111")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items": [{"$type": "PhysicalInstance", "Agency": "fr.insee", "ID": "pi-111", "Version": "1"}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DDI_DUPLICATE_CODE_VALUE"))
                .andExpect(jsonPath("$.params.id").value("cl-1"))
                .andExpect(jsonPath("$.params.value").value("1"));
    }

    @Test
    void shouldReturnConflictWithMessageWhenDuplicationTargetHasNoScheme() throws Exception {
        String message = "L'opération (StudyUnit fr.insee/su-1) n'a pas de VariableScheme pour ranger ses variables";
        when(ddiService.duplicatePhysicalInstance(eq("fr.insee"), eq("pi-111"), any()))
                .thenThrow(new MissingSchemeException(
                        MissingSchemeException.Code.STUDY_UNIT_MISSING_VARIABLE_SCHEME,
                        Map.of("studyUnit", "fr.insee/su-1"),
                        message));

        mockMvc.perform(post("/ddi/physical-instance/fr.insee/pi-111/duplicate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"physicalInstanceLabel": "PI (copy)", "groupId": "group-1", "groupAgency": "fr.insee",
                                 "studyUnitId": "su-1", "studyUnitAgency": "fr.insee"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(jsonPath("$.code").value("STUDY_UNIT_MISSING_VARIABLE_SCHEME"))
                .andExpect(jsonPath("$.params.studyUnit").value("fr.insee/su-1"));
    }

    @Test
    void shouldReturnConflictWithMessageWhenSavedInstanceHasNoScheme() throws Exception {
        String message = "La série (Group fr.insee/group-1) n'a pas de CodeListScheme pour ranger ses listes de codes";
        doThrow(new MissingSchemeException(
                        MissingSchemeException.Code.GROUP_MISSING_CODE_LIST_SCHEME,
                        Map.of("group", "fr.insee/group-1"),
                        message))
                .when(ddiService)
                .updateFullPhysicalInstance(eq("fr.insee"), eq("pi-111"), any());

        mockMvc.perform(put("/ddi/physical-instance/fr.insee/pi-111")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items": [{"$type": "PhysicalInstance", "Agency": "fr.insee", "ID": "pi-111", "Version": "1"}]}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(jsonPath("$.code").value("GROUP_MISSING_CODE_LIST_SCHEME"))
                .andExpect(jsonPath("$.params.group").value("fr.insee/group-1"));
    }

    @Test
    void shouldReturnBadRequestWithCodeWhenReusedVariablesAreNotInTheSource() throws Exception {
        when(ddiService.reuseVariables(eq("fr.insee"), eq("pi-111"), any()))
                .thenThrow(InvalidReuseVariablesException.notInSource(List.of("VAR_X")));

        mockMvc.perform(post("/ddi/physical-instance/fr.insee/pi-111/reuse-variables")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"physicalInstanceLabel": "PI", "groupId": "group-1", "groupAgency": "fr.insee",
                                 "variableIds": ["VAR_X"]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REUSE_VARIABLES_NOT_IN_SOURCE"))
                .andExpect(jsonPath("$.params.variables").value("VAR_X"));
    }

    @Test
    void should_return_bad_request_with_code_when_the_rollover_targets_the_source_study_unit() throws Exception {
        when(ddiService.rollover(eq("fr.insee"), eq("pi-111"), any()))
                .thenThrow(InvalidRolloverException.sameStudyUnit("fr.insee", "su-1"));

        mockMvc.perform(post("/ddi/physical-instance/fr.insee/pi-111/rollover")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"physicalInstanceLabel": "PI", "studyUnitId": "su-1", "studyUnitAgency": "fr.insee",
                                 "groupId": "group-1", "groupAgency": "fr.insee", "variables": [{"sourceId": "VAR_1"}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ROLLOVER_SAME_STUDY_UNIT"))
                .andExpect(jsonPath("$.params.studyUnitId").value("su-1"));
    }
}
