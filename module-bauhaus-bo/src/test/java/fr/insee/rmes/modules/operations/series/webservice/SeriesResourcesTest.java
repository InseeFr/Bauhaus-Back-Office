package fr.insee.rmes.modules.operations.series.webservice;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import fr.insee.rmes.modules.commons.configuration.LogRequestFilter;
import fr.insee.rmes.modules.operations.legacy.model.PartialOperationSeries;
import fr.insee.rmes.modules.operations.legacy.model.PartialOperationSeriesBuilder;
import fr.insee.rmes.modules.operations.legacy.services.OperationsDocumentationsService;
import fr.insee.rmes.modules.operations.legacy.services.OperationsService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.hateoas.MediaTypes;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@WebMvcTest(
        value = SeriesResources.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = LogRequestFilter.class),
        excludeAutoConfiguration = OAuth2ResourceServerAutoConfiguration.class)
@AutoConfigureMockMvc(addFilters = false)
class SeriesResourcesTest {

    @MockitoBean
    protected OperationsService operationsService;

    @MockitoBean
    protected OperationsDocumentationsService documentationsService;

    @Autowired
    MockMvc mockMvc;

    @Test
    void getSeries_shouldReturnListOfSeriesWithHalJson() throws Exception {
        // Given
        PartialOperationSeries series1 = PartialOperationSeriesBuilder.builder()
                .id("s1")
                .iri("http://example.org/series/s1")
                .label("Series 1")
                .altLabel("Alt Series 1")
                .build();

        PartialOperationSeries series2 = PartialOperationSeriesBuilder.builder()
                .id("s2")
                .iri("http://example.org/series/s2")
                .label("Series 2")
                .altLabel("Alt Series 2")
                .build();

        List<PartialOperationSeries> seriesList = List.of(series1, series2);
        when(operationsService.getSeries()).thenReturn(seriesList);

        // When & Then
        mockMvc.perform(MockMvcRequestBuilders.get("/operations/series"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaTypes.HAL_JSON))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id", is("s1")))
                .andExpect(jsonPath("$[0].label", is("Series 1")))
                .andExpect(jsonPath("$[0].altLabel", is("Alt Series 1")))
                .andExpect(jsonPath("$[0]._links.self.href", is("http://localhost/operations/series/s1")))
                .andExpect(jsonPath("$[1].id", is("s2")))
                .andExpect(jsonPath("$[1].label", is("Series 2")))
                .andExpect(jsonPath("$[1].altLabel", is("Alt Series 2")))
                .andExpect(jsonPath("$[1]._links.self.href", is("http://localhost/operations/series/s2")));
    }

    @Test
    void getSeries_shouldReturnEmptyListWhenNoSeries() throws Exception {
        // Given
        when(operationsService.getSeries()).thenReturn(List.of());

        // When & Then
        mockMvc.perform(MockMvcRequestBuilders.get("/operations/series"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaTypes.HAL_JSON))
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
