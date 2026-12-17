package fr.insee.rmes.modules.classifications.nomenclatures.webservice;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fr.insee.rmes.modules.classifications.nomenclatures.domain.exceptions.ClassificationAlreadyPublishedException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.exceptions.ClassificationNotFoundException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassification;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassificationLevel;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationItemsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationLevelsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationsService;
import fr.insee.rmes.modules.commons.configuration.LogRequestFilter;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        value = ClassificationsResources.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = LogRequestFilter.class),
        excludeAutoConfiguration = OAuth2ResourceServerAutoConfiguration.class,
        properties = "fr.insee.rmes.bauhaus.modules.classifications.enabled=true")
@AutoConfigureMockMvc(addFilters = false)
class ClassificationsResourcesTest {

    @MockitoBean
    ClassificationsService classificationsService;

    @MockitoBean
    ClassificationLevelsService classificationLevelsService;

    @MockitoBean
    ClassificationItemsService classificationItemsService;

    @Autowired
    MockMvc mockMvc;

    @Test
    void the_classifications_are_listed_with_a_link_to_each_of_them() throws Exception {
        when(classificationsService.getClassifications())
                .thenReturn(List.of(new PartialClassification("naf2025", "NAF 2025", "NAF")));

        mockMvc.perform(get("/classifications"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("naf2025"))
                .andExpect(jsonPath("$[0].altLabels").value("NAF"))
                .andExpect(jsonPath("$[0]._links.self.href")
                        .value("http://localhost/classifications/classification/naf2025"));
    }

    @Test
    void the_absent_values_of_a_level_are_left_out() throws Exception {
        when(classificationLevelsService.getLevels("naf2025"))
                .thenReturn(List.of(new PartialClassificationLevel("section", "Section", null)));

        mockMvc.perform(get("/classifications/classification/{id}/levels", "naf2025"))
                .andExpect(status().isOk())
                .andExpect(content().json("[{\"id\":\"section\",\"labelLg1\":\"Section\"}]", true));
    }

    @Test
    void publishing_an_unknown_classification_answers_not_found() throws Exception {
        doThrow(new ClassificationNotFoundException("naf2025"))
                .when(classificationsService)
                .publishClassification("naf2025");

        mockMvc.perform(put("/classifications/classification/{id}/validate", "naf2025"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("1141"));
    }

    @Test
    void publishing_an_already_published_classification_answers_bad_request() throws Exception {
        doThrow(new ClassificationAlreadyPublishedException("naf2025"))
                .when(classificationsService)
                .publishClassification("naf2025");

        mockMvc.perform(put("/classifications/classification/{id}/validate", "naf2025"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("1301"))
                .andExpect(jsonPath("$.message").value("This classification is already published"));
    }

    @Test
    void publishing_a_classification_answers_its_identifier() throws Exception {
        mockMvc.perform(put("/classifications/classification/{id}/validate", "naf2025"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.identifier").value("naf2025"));
    }
}
