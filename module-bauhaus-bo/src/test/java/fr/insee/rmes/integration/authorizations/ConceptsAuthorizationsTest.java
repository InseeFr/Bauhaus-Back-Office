package fr.insee.rmes.integration.authorizations;

import static fr.insee.rmes.integration.authorizations.TokenForTestsConfiguration.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fr.insee.rmes.config.auth.UserAuthTestConfiguration;
import fr.insee.rmes.integration.AbstractResourcesEnvProd;
import fr.insee.rmes.modules.commons.configuration.LogRequestFilter;
import fr.insee.rmes.modules.concepts.concept.webservice.ConceptsResources;
import fr.insee.rmes.modules.concepts.legacy.services.ConceptsService;
import fr.insee.rmes.modules.users.domain.exceptions.MissingUserInformationException;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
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

@WebMvcTest(
        controllers = ConceptsResources.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = LogRequestFilter.class),
        properties = {"fr.insee.rmes.bauhaus.modules.concepts.enabled=true", "fr.insee.rmes.bauhaus.extensions=pdf,odt"
        })
@Import({ConceptsResources.class, UserAuthTestConfiguration.class})
class ConceptsAuthorizationTest extends AbstractResourcesEnvProd {
    @Configuration
    @EnableMethodSecurity(securedEnabled = true)
    static class TestSecurityConfiguration {
        // Configuration minimale pour activer method security
    }

    @MockitoBean
    ConceptsService conceptsService;

    @MockitoBean
    fr.insee.rmes.modules.concepts.concept.domain.port.clientside.ConceptsService hexagonalConceptsService;

    static String conceptVersion = "16";
    static String id = "2025";

    @ParameterizedTest
    @MethodSource("TestGetEndpointsOkWhenAnyRole")
    void getObjectWithAnyRole(String url) throws Exception, MissingUserInformationException {
        when(checker.hasAccess(anyString(), anyString(), any(), any())).thenReturn(true);

        configureJwtDecoderMock(jwtDecoder, idep, timbre, List.of());
        mvc.perform(get(url).header("Authorization", "Bearer toto").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    static Collection<Arguments> TestGetEndpointsOkWhenAnyRole() {
        return Arrays.asList(
                Arguments.of("/concepts"),
                Arguments.of("/concepts/toValidate"),
                Arguments.of("/concepts/concept/" + id + "/notes/16" + conceptVersion),
                Arguments.of("/concepts/concept/" + id + "/links"),
                Arguments.of("/concepts/concept/export/" + id),
                Arguments.of("/concepts/advanced-search"),
                Arguments.of("/concepts/concept/" + id));
    }

    @ParameterizedTest
    @MethodSource("TestRoleCaseForPublishConcept")
    void publishConcept(Integer code, boolean hasAccessReturn) throws Exception, MissingUserInformationException {
        when(checker.hasAccess(any(), any(), any(), any())).thenReturn(hasAccessReturn);
        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());
        var request = put("/concepts/c1116/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content("[\"c1116\"]");
        request.header("Authorization", "Bearer toto");
        mvc.perform(request).andExpect(status().is(code));
    }

    static Collection<Arguments> TestRoleCaseForPublishConcept() {
        return Arrays.asList(Arguments.of(204, true), Arguments.of(403, false));
    }

    /**
     * Corps valide : la validation du @RequestBody passe avant le contrôle RBAC, un corps sans
     * prefLabelLg1 ni disseminationStatus répondrait 400 sans atteindre le contrôle testé ici.
     */
    private static final String CONCEPT_BODY = """
            {"prefLabelLg1": "Concept",
             "disseminationStatus": "http://id.insee.fr/codes/base/statutDiffusion/Prive",
             "creator": "DG75-G401",
             "contributor": "DG75-L201"}""";

    @ParameterizedTest
    @MethodSource("TestRoleCaseForCreateConcept")
    void createConcept(Integer code, boolean hasAccessReturn) throws Exception, MissingUserInformationException {
        when(checker.hasCreateAccess(any(), any(), any())).thenReturn(hasAccessReturn);
        when(conceptsService.setConcept(anyString())).thenReturn("c1001");
        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());
        var request = post("/concepts/concept")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content(CONCEPT_BODY);
        request.header("Authorization", "Bearer toto");
        mvc.perform(request).andExpect(status().is(code));
    }

    static Collection<Arguments> TestRoleCaseForCreateConcept() {
        return Arrays.asList(Arguments.of(201, true), Arguments.of(403, false));
    }

    /**
     * Un concept n'existe pas encore à sa création : le contrôle par timbre porte sur son
     * gestionnaire posté ({@code dc:contributor}), que l'utilisateur doit compter parmi ses
     * organisations.
     */
    @Test
    void create_concept_checks_the_creation_access_on_the_posted_contributor()
            throws Exception, MissingUserInformationException {
        when(checker.hasCreateAccess(eq("CONCEPT_CONCEPT"), eq(List.of("DG75-L201")), any()))
                .thenReturn(true);
        when(conceptsService.setConcept(anyString())).thenReturn("c1001");
        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());
        var request = post("/concepts/concept")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content(CONCEPT_BODY);
        request.header("Authorization", "Bearer toto");
        mvc.perform(request).andExpect(status().isCreated());
    }
}
