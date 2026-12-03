package fr.insee.rmes.integration.authorizations;

import static fr.insee.rmes.integration.authorizations.TokenForTestsConfiguration.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fr.insee.rmes.config.auth.UserAuthTestConfiguration;
import fr.insee.rmes.integration.AbstractResourcesEnvProd;
import fr.insee.rmes.modules.classifications.correspondences.domain.port.clientside.ClassificationCorrespondencesService;
import fr.insee.rmes.modules.classifications.correspondences.webservice.ClassificationCorrespondencesResources;
import fr.insee.rmes.modules.classifications.families.domain.port.clientside.ClassificationFamiliesService;
import fr.insee.rmes.modules.classifications.families.webservice.ClassificationFamiliesResources;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationItemsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationLevelsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationsService;
import fr.insee.rmes.modules.classifications.nomenclatures.webservice.ClassificationsResources;
import fr.insee.rmes.modules.classifications.series.domain.port.clientside.ClassificationSeriesService;
import fr.insee.rmes.modules.classifications.series.webservice.ClassificationSeriesResources;
import fr.insee.rmes.modules.commons.configuration.LogRequestFilter;
import fr.insee.rmes.modules.users.domain.exceptions.MissingUserInformationException;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(
        controllers = {
            ClassificationsResources.class,
            ClassificationFamiliesResources.class,
            ClassificationSeriesResources.class,
            ClassificationCorrespondencesResources.class
        },
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = LogRequestFilter.class),
        properties = {
            "fr.insee.rmes.bauhaus.modules.classifications.enabled=true",
            "fr.insee.rmes.bauhaus.extensions=pdf,odt"
        })
@Import({
    ClassificationsResources.class,
    ClassificationFamiliesResources.class,
    ClassificationSeriesResources.class,
    ClassificationCorrespondencesResources.class,
    UserAuthTestConfiguration.class
})
class TestClassificationsRessourcesEnvProd extends AbstractResourcesEnvProd {

    @Configuration
    @EnableMethodSecurity(securedEnabled = true)
    static class TestSecurityConfiguration {
        // Configuration minimale pour activer method security
    }

    @MockitoBean
    private ClassificationsService classificationsService;

    @MockitoBean
    private ClassificationLevelsService classificationLevelsService;

    @MockitoBean
    private ClassificationItemsService classificationItemsService;

    @MockitoBean
    private ClassificationFamiliesService classificationFamiliesService;

    @MockitoBean
    private ClassificationSeriesService classificationSeriesService;

    @MockitoBean
    private ClassificationCorrespondencesService classificationCorrespondencesService;

    static String familyId = "10";
    static String levelId = "12";
    static String itemId = "14";
    static String conceptVersion = "16";
    static String correspondenceId = "18";
    static String associationId = "20";

    @ParameterizedTest
    @MethodSource("testClassificationFamiliesGetEndpoint")
    void getClassificationsFamilies(String url, Integer code, boolean hasAccessReturn)
            throws Exception, MissingUserInformationException {
        when(checker.hasAccess(any(), any(), any(), any())).thenReturn(hasAccessReturn);

        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());

        var request = get(url).contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON);
        request.header("Authorization", "Bearer toto");

        mvc.perform(request).andExpect(status().is(code));
    }

    static Collection<Arguments> testClassificationFamiliesGetEndpoint() {
        return Arrays.asList(
                Arguments.of("/classifications/families", 200, true),
                Arguments.of("/classifications/families", 403, false),
                Arguments.of("/classifications/family/1", 200, true),
                Arguments.of("/classifications/family/1", 403, false),
                Arguments.of("/classifications/family/1/members", 200, true),
                Arguments.of("/classifications/family/1/members", 403, false));
    }

    @ParameterizedTest
    @MethodSource("testClassificationSeriesGetEndpoint")
    void getClassificationsSeries(String url, Integer code, boolean hasAccessReturn)
            throws Exception, MissingUserInformationException {
        when(checker.hasAccess(any(), any(), any(), any())).thenReturn(hasAccessReturn);

        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());

        var request = get(url).contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON);
        request.header("Authorization", "Bearer toto");

        mvc.perform(request).andExpect(status().is(code));
    }

    static Collection<Arguments> testClassificationSeriesGetEndpoint() {
        return Arrays.asList(
                Arguments.of("/classifications/series", 200, true),
                Arguments.of("/classifications/series", 403, false),
                Arguments.of("/classifications/series/" + familyId, 200, true),
                Arguments.of("/classifications/series/" + familyId, 403, false),
                Arguments.of("/classifications/series/" + familyId + "/members", 200, true),
                Arguments.of("/classifications/series/" + familyId + "/members", 403, false));
    }

    @ParameterizedTest
    @MethodSource("testClassificationGetEndpoint")
    void getClassifications(String url, Integer code, boolean hasAccessReturn)
            throws Exception, MissingUserInformationException {
        when(checker.hasAccess(any(), any(), any(), any())).thenReturn(hasAccessReturn);

        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());

        var request = get(url).contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON);
        request.header("Authorization", "Bearer toto");

        mvc.perform(request).andExpect(status().is(code));
    }

    static Collection<Arguments> testClassificationGetEndpoint() {
        return Arrays.asList(
                Arguments.of("/classifications", 200, true),
                Arguments.of("/classifications", 403, false),
                Arguments.of("/classifications/classification/" + familyId, 200, true),
                Arguments.of("/classifications/classification/" + familyId, 403, false),
                Arguments.of("/classifications/classification/" + familyId + "/items", 200, true),
                Arguments.of("/classifications/classification/" + familyId + "/items", 403, false),
                Arguments.of("/classifications/classification/" + familyId + "/level/" + levelId, 200, true),
                Arguments.of("/classifications/classification/" + familyId + "/level/" + levelId, 403, false),
                Arguments.of(
                        "/classifications/classification/" + familyId + "/level/" + levelId + "/members", 200, true),
                Arguments.of(
                        "/classifications/classification/" + familyId + "/level/" + levelId + "/members", 403, false),
                Arguments.of("/classifications/classification/" + familyId + "/item/" + itemId, 200, true),
                Arguments.of("/classifications/classification/" + familyId + "/item/" + itemId, 403, false),
                Arguments.of(
                        "/classifications/classification/" + familyId + "/item/" + itemId + "/notes/" + conceptVersion,
                        200,
                        true),
                Arguments.of(
                        "/classifications/classification/" + familyId + "/item/" + itemId + "/notes/" + conceptVersion,
                        403,
                        false),
                Arguments.of("/classifications/classification/" + familyId + "/levels", 200, true),
                Arguments.of("/classifications/classification/" + familyId + "/levels", 403, false),
                Arguments.of(
                        "/classifications/classification/" + familyId + "/item/" + itemId + "/narrowers", 200, true),
                Arguments.of(
                        "/classifications/classification/" + familyId + "/item/" + itemId + "/narrowers", 403, false),
                Arguments.of("/classifications/correspondences", 200, true),
                Arguments.of("/classifications/correspondences", 403, false),
                Arguments.of("/classifications/correspondence/" + familyId, 200, true),
                Arguments.of("/classifications/correspondence/" + familyId, 403, false),
                Arguments.of("/classifications/correspondence/" + familyId + "associations", 200, true),
                Arguments.of("/classifications/correspondence/" + familyId + "associations", 403, false),
                Arguments.of(
                        "/classifications/correspondence/" + correspondenceId + "/association/" + associationId,
                        200,
                        true),
                Arguments.of(
                        "/classifications/correspondence/" + correspondenceId + "/association/" + associationId,
                        403,
                        false));
    }

    @ParameterizedTest
    @MethodSource("TestRoleCaseForPublishClassification")
    void publishClassification(Integer code, boolean hasAccessReturn)
            throws Exception, MissingUserInformationException {
        when(checker.hasAccess(any(), any(), any(), any())).thenReturn(hasAccessReturn);

        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());

        var request = put("/classifications/classification/" + familyId + "/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content("{\"id\": \"1\"}");
        request.header("Authorization", "Bearer toto");

        mvc.perform(request).andExpect(status().is(code));
    }

    static Collection<Arguments> TestRoleCaseForPublishClassification() {
        return Arrays.asList(Arguments.of(200, true), Arguments.of(403, false));
    }

    @ParameterizedTest
    @MethodSource("TestRoleCaseForUploadClassification")
    void updateClassificationItemWhenAnyRole(Integer code, boolean hasAccessReturn)
            throws Exception, MissingUserInformationException {
        when(checker.hasAccess(any(), any(), any(), any())).thenReturn(hasAccessReturn);

        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());

        var request = put("/classifications/classification/" + familyId + "/item/" + itemId)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content("{\"prefLabelLg1\": \"Libellé\", \"prefLabelLg2\": \"Label\"}");
        request.header("Authorization", "Bearer toto");

        mvc.perform(request).andExpect(status().is(code));
    }

    static Collection<Arguments> TestRoleCaseForUploadClassification() {
        return Arrays.asList(Arguments.of(200, true), Arguments.of(403, false));
    }

    /**
     * La stratégie STAMP compare le timbre de l'utilisateur aux contributeurs de la nomenclature :
     * chaque écriture, sur la nomenclature ou sur l'un de ses postes, doit donc transmettre
     * l'identifiant de la nomenclature au contrôle d'accès. Seul cet identifiant est autorisé.
     */
    static Collection<Arguments> classificationWritesCheckedOnTheClassificationId() {
        return Arrays.asList(
                Arguments.of(
                        "UPDATE",
                        put("/classifications/classification/" + familyId)
                                .content("{\"prefLabelLg1\": \"Nomenclature\", \"prefLabelLg2\": \"Classification\"}")),
                Arguments.of("PUBLISH", put("/classifications/classification/" + familyId + "/validate")),
                Arguments.of(
                        "UPDATE",
                        put("/classifications/classification/" + familyId + "/item/" + itemId)
                                .content("{\"prefLabelLg1\": \"Libellé\", \"prefLabelLg2\": \"Label\"}")));
    }

    @ParameterizedTest
    @MethodSource("classificationWritesCheckedOnTheClassificationId")
    void checks_the_access_on_the_classification_id(String privilege, MockHttpServletRequestBuilder request)
            throws Exception, MissingUserInformationException {
        when(checker.hasAccess(eq("CLASSIFICATION_CLASSIFICATION"), eq(privilege), eq(familyId), any()))
                .thenReturn(true);
        configureJwtDecoderMock(jwtDecoder, idep, timbre, Collections.emptyList());

        request.contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer toto");

        mvc.perform(request).andExpect(status().isOk());
    }
}
