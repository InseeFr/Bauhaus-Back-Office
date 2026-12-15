package fr.insee.rmes.modules.commons.webservice;

import static fr.insee.rmes.modules.commons.webservice.ApiErrorContract.apiError;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fr.insee.rmes.modules.commons.configuration.LogRequestFilter;
import fr.insee.rmes.modules.datasets.datasets.webservice.DatasetResources;
import fr.insee.rmes.modules.datasets.legacy.services.datasets.DatasetService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Contrat d'erreur de validation, commun à tous les modules : un corps de requête refusé
 * répond 400 avec {@code {"errors":[{"field","message"}]}}.
 * <p>
 * Le test vérifie aussi que le handler de validation passe devant le filet
 * {@link UnexpectedErrorHandler}, qui répondrait sinon par un message générique sans les champs.
 */
@WebMvcTest(
        value = DatasetResources.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = LogRequestFilter.class),
        excludeAutoConfiguration = OAuth2ResourceServerAutoConfiguration.class,
        properties = {"fr.insee.rmes.bauhaus.modules.datasets.enabled=true"})
@AutoConfigureMockMvc(addFilters = false)
class ValidationErrorContractTest {

    @MockitoBean
    private DatasetService datasetService;

    @Autowired
    private MockMvc mockMvc;

    /** Contrainte Bean Validation violée : MethodArgumentNotValidException. */
    @Test
    void violated_constraint_should_name_the_faulty_field() throws Exception {
        mockMvc.perform(patch("/datasets/{id}", "d1")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"numObservations": -1}"""))
                .andExpect(status().isBadRequest())
                .andExpect(apiError())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST_BODY"))
                .andExpect(jsonPath("$.message").value("The submitted data is invalid"))
                .andExpect(jsonPath("$.errors[0].field").value("numObservations"))
                .andExpect(jsonPath("$.errors[0].message").value("La valeur doit être strictement positive."));
    }

    /**
     * Corps illisible : HttpMessageNotReadableException. Sans cette branche, le typage des
     * champs (lot 11, {@code year}) rendrait un 400 nu, hors contrat.
     */
    @Test
    void unreadable_body_should_follow_the_same_contract() throws Exception {
        mockMvc.perform(patch("/datasets/{id}", "d1")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"numObservations": "pas-un-entier"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(apiError())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST_BODY"))
                .andExpect(jsonPath("$.message").value("The submitted data is invalid"))
                .andExpect(jsonPath("$.errors[0].field").value("numObservations"))
                .andExpect(jsonPath("$.errors[0].message").value("La valeur doit être un nombre entier."));
    }

    /** JSON malformé : l'erreur porte sur le corps entier, sans exposer l'état du parseur. */
    @Test
    void malformed_body_should_be_reported_on_the_whole_body() throws Exception {
        mockMvc.perform(patch("/datasets/{id}", "d1")
                        .contentType(APPLICATION_JSON)
                        .content("{\"numObservations\": "))
                .andExpect(status().isBadRequest())
                .andExpect(apiError())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST_BODY"))
                .andExpect(jsonPath("$.message").value("The submitted data is invalid"))
                .andExpect(jsonPath("$.errors[0].field").value("body"))
                .andExpect(jsonPath("$.errors[0].message").value("Le corps de la requête n'a pas pu être lu."));
    }

    /** Le DTO se refuse lui-même dans son constructeur : son message est relayé tel quel. */
    @Test
    void body_refused_by_the_dto_should_carry_its_message() throws Exception {
        mockMvc.perform(patch("/datasets/{id}", "d1")
                        .contentType(APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(apiError())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST_BODY"))
                .andExpect(jsonPath("$.message").value("The submitted data is invalid"))
                .andExpect(jsonPath("$.errors[0].field").value("body"))
                .andExpect(jsonPath("$.errors[0].message")
                        .value("Renseignez au moins un de ces champs : updated, issued, numObservations,"
                                + " numSeries, temporal."));
    }
}
