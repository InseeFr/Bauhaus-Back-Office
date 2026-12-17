package fr.insee.rmes.integration.authorizations;

import static fr.insee.rmes.integration.authorizations.TokenForTestsConfiguration.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fr.insee.rmes.config.auth.UserAuthTestConfiguration;
import fr.insee.rmes.integration.AbstractResourcesEnvProd;
import fr.insee.rmes.modules.commons.configuration.LogRequestFilter;
import fr.insee.rmes.modules.operations.indicators.webservice.IndicatorsResources;
import fr.insee.rmes.modules.operations.legacy.services.OperationsService;
import fr.insee.rmes.modules.users.domain.exceptions.MissingUserInformationException;
import java.util.Collections;
import java.util.stream.Stream;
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

@WebMvcTest(
        controllers = IndicatorsResources.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = LogRequestFilter.class),
        properties = {
            "fr.insee.rmes.bauhaus.modules.operations.enabled=true",
            "fr.insee.rmes.bauhaus.extensions=pdf,odt"
        })
@Import({IndicatorsResources.class, UserAuthTestConfiguration.class})
class TestIndicatorsResourcesAuthorizationsEnvProd extends AbstractResourcesEnvProd {

    @Configuration
    @EnableMethodSecurity(securedEnabled = true)
    static class TestSecurityConfiguration {
        // Configuration minimale pour activer method security
    }

    @MockitoBean
    private OperationsService operationsService;

    private static Stream<Arguments> provideIndicatorDataGet() {
        return Stream.of(
                Arguments.of("/operations/indicators", 200, true),
                Arguments.of("/operations/indicators", 403, false),
                Arguments.of("/operations/indicators/withSims", 200, true),
                Arguments.of("/operations/indicators/withSims", 403, false),
                Arguments.of("/operations/indicator/1", 200, true),
                Arguments.of("/operations/indicator/1", 403, false));
    }

    @MethodSource("provideIndicatorDataGet")
    @ParameterizedTest
    void getIndicator(String url, Integer code, boolean hasAccessReturn)
            throws Exception, MissingUserInformationException {
        when(checker.hasAccess(any(), any(), any(), any())).thenReturn(hasAccessReturn);
        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());

        var request = get(url).contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON);
        request.header("Authorization", "Bearer toto");

        mvc.perform(request).andExpect(status().is(code));
    }

    /**
     * Corps valide : la validation du @RequestBody passe avant le contrôle RBAC, un corps sans
     * prefLabelLg1 répondrait 400 sans jamais atteindre le HasAccess testé ici — y compris dans le
     * cas 403.
     */
    private static final String INDICATOR_BODY = """
            {"prefLabelLg1": "Indicateur", "prefLabelLg2": "Indicator", "creators": ["DG75-L201"],
             "wasGeneratedBy": [{"id": "s1", "type": "series"}]}""";

    private static Stream<Arguments> provideIndicatorData() {
        return Stream.of(Arguments.of(200, true), Arguments.of(403, false));
    }

    @MethodSource("provideIndicatorData")
    @ParameterizedTest
    void postIndicator(Integer code, boolean hasAccessReturn) throws Exception, MissingUserInformationException {
        when(checker.hasCreateAccess(any(), any(), any())).thenReturn(hasAccessReturn);
        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());

        var request = post("/operations/indicator")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content(INDICATOR_BODY);
        request.header("Authorization", "Bearer toto");

        mvc.perform(request).andExpect(status().is(code));
    }

    @MethodSource("provideIndicatorData")
    @ParameterizedTest
    void putIndicator(Integer code, boolean hasAccessReturn) throws Exception, MissingUserInformationException {
        when(checker.hasAccess(any(), any(), any(), any())).thenReturn(hasAccessReturn);
        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());

        var request = put("/operations/indicator/1")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content(INDICATOR_BODY);
        request.header("Authorization", "Bearer toto");

        mvc.perform(request).andExpect(status().is(code));
    }

    @MethodSource("provideIndicatorData")
    @ParameterizedTest
    void validateIndicator(Integer code, boolean hasAccessReturn) throws Exception, MissingUserInformationException {
        when(checker.hasAccess(any(), any(), any(), any())).thenReturn(hasAccessReturn);
        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());

        var request = put("/operations/indicator/1/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content("{\"id\": \"1\"} ");
        request.header("Authorization", "Bearer toto");

        mvc.perform(request).andExpect(status().is(code));
    }
}
