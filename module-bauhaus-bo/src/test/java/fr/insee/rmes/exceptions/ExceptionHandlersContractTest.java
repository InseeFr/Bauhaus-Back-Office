package fr.insee.rmes.exceptions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.commons.configuration.LogRequestFilter;
import fr.insee.rmes.modules.commons.domain.GenericInternalServerException;
import fr.insee.rmes.modules.operations.msd.domain.NotFoundAttributeException;
import fr.insee.rmes.modules.operations.msd.domain.OperationDocumentationRubricWithoutRangeException;
import java.nio.file.NoSuchFileException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.oauth2.server.resource.autoconfigure.OAuth2ResourceServerAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(
        controllers = ExceptionHandlersContractTest.FailingResources.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = LogRequestFilter.class),
        excludeAutoConfiguration = OAuth2ResourceServerAutoConfiguration.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(ExceptionHandlersContractTest.FailingResources.class)
class ExceptionHandlersContractTest {

    @RestController
    @RequestMapping("/test-legacy-errors")
    static class FailingResources {

        @GetMapping("/rmes")
        String rmes() throws RmesException {
            throw new RmesException(
                    404, "{\"message\":\"Series not found\",\"code\":\"SERIES_NOT_FOUND\",\"id\":\"s1\"}");
        }

        @GetMapping("/rmes-file")
        String rmesFile() {
            throw new RmesFileException("report.odt", "MinIO down", new IllegalStateException("MinIO down"));
        }

        @GetMapping("/no-such-file")
        String noSuchFile() throws NoSuchFileException {
            throw new NoSuchFileException("/var/bauhaus/storage/report.odt");
        }

        @GetMapping("/runtime-bad-request")
        String runtimeBadRequest() {
            throw new RmesRuntimeBadRequestException("The label is mandatory");
        }

        @GetMapping("/generic-internal")
        String genericInternal() throws GenericInternalServerException {
            throw new GenericInternalServerException("{\"message\":\"SPARQL failed\"}");
        }

        @GetMapping("/attribute-not-found")
        String attributeNotFound() throws NotFoundAttributeException {
            throw new NotFoundAttributeException("I.1.1");
        }

        @GetMapping("/rubric-without-range")
        String rubricWithoutRange() throws OperationDocumentationRubricWithoutRangeException {
            throw new OperationDocumentationRubricWithoutRangeException("I.6.4");
        }
    }

    @Autowired
    MockMvc mockMvc;

    private void assertError(String path, int status, String body) throws Exception {
        mockMvc.perform(get("/test-legacy-errors/" + path))
                .andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json(body, JsonCompareMode.STRICT));
    }

    @Test
    void a_rmes_exception_answers_its_status_message_code_and_params() throws Exception {
        assertError(
                "rmes",
                404,
                "{\"message\":\"Series not found\",\"code\":\"SERIES_NOT_FOUND\",\"params\":{\"id\":\"s1\"}}");
    }

    @Test
    void a_rmes_file_exception_answers_a_generic_500() throws Exception {
        assertError(
                "rmes-file",
                500,
                "{\"message\":\"An unexpected error occurred. Please try again later.\",\"code\":\"INTERNAL_SERVER_ERROR\"}");
    }

    @Test
    void a_missing_file_answers_404() throws Exception {
        assertError("no-such-file", 404, "{\"message\":\"The requested file does not exist.\",\"code\":\"NOT_FOUND\"}");
    }

    @Test
    void a_runtime_bad_request_answers_400_with_its_message() throws Exception {
        assertError("runtime-bad-request", 400, "{\"message\":\"The label is mandatory\",\"code\":\"BAD_REQUEST\"}");
    }

    @Test
    void a_generic_internal_server_exception_answers_a_generic_500() throws Exception {
        assertError(
                "generic-internal",
                500,
                "{\"message\":\"An unexpected error occurred. Please try again later.\",\"code\":\"INTERNAL_SERVER_ERROR\"}");
    }

    @Test
    void an_unknown_msd_attribute_answers_404_naming_it() throws Exception {
        assertError(
                "attribute-not-found",
                404,
                "{\"message\":\"The attribute I.1.1 does not exist.\",\"code\":\"NOT_FOUND\"}");
    }

    @Test
    void a_rubric_without_range_answers_400_naming_it() throws Exception {
        assertError(
                "rubric-without-range",
                400,
                "{\"message\":\"At least one attribute has no range: I.6.4\",\"code\":\"BAD_REQUEST\"}");
    }
}
