package fr.insee.rmes.modules;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import fr.insee.rmes.modules.archfixtures.domain.model.JacksonAnnotatedModel;
import fr.insee.rmes.modules.archfixtures.domain.model.JacksonDatabindModel;
import fr.insee.rmes.modules.archfixtures.domain.services.JacksonAnnotatedService;
import java.util.List;
import org.junit.jupiter.api.Test;

class DomainDependenciesRuleTest {

    @Test
    void jackson_annotations_on_a_domain_model_are_allowed() {
        assertThat(violations(JacksonAnnotatedModel.class)).isEmpty();
    }

    @Test
    void jackson_databind_in_a_domain_model_is_reported() {
        assertThat(violations(JacksonDatabindModel.class))
                .isNotEmpty()
                .allSatisfy(violation -> assertThat(violation).contains("com.fasterxml.jackson.databind"));
    }

    @Test
    void jackson_annotations_outside_the_domain_model_are_reported() {
        assertThat(violations(JacksonAnnotatedService.class))
                .isNotEmpty()
                .allSatisfy(violation -> assertThat(violation).contains("com.fasterxml.jackson.annotation"));
    }

    private static List<String> violations(Class<?> fixture) {
        JavaClasses classes = new ClassFileImporter().importClasses(fixture);
        return HexagonaleArchTest.DOMAIN_DEPENDENCIES
                .evaluate(classes)
                .getFailureReport()
                .getDetails();
    }
}
