package fr.insee.rmes;

import static org.assertj.core.api.Assertions.assertThat;

import fr.insee.rmes.modules.clientconfig.domain.model.ModuleConfig;
import fr.insee.rmes.modules.clientconfig.domain.model.ModuleSettings;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class BauhausConfigurationTest {

    @Test
    void should_expose_the_enabled_modules_in_declaration_order_with_their_identifier() {
        Map<String, ModuleSettings> modules = new LinkedHashMap<>();
        modules.put("concepts", new ModuleSettings(true, true, true));
        modules.put("classifications", new ModuleSettings(true, false, true));

        assertThat(configurationWith(modules).enabledModules())
                .containsExactly(
                        new ModuleConfig("concepts", true, true), new ModuleConfig("classifications", false, true));
    }

    @Test
    void should_leave_out_a_disabled_module() {
        Map<String, ModuleSettings> modules = new LinkedHashMap<>();
        modules.put("concepts", new ModuleSettings(true, true, true));
        modules.put("ddi", new ModuleSettings(false, false, false));

        assertThat(configurationWith(modules).enabledModules())
                .containsExactly(new ModuleConfig("concepts", true, true));
    }

    @Test
    void should_expose_no_module_when_none_is_declared() {
        assertThat(configurationWith(null).enabledModules()).isEmpty();
    }

    @Test
    void the_application_refuses_to_start_with_an_unknown_env() {
        new ApplicationContextRunner()
                .withUserConfiguration(TestConfig.class)
                .withPropertyValues("fr.insee.rmes.bauhaus.env=recette")
                .run(context -> assertThat(context)
                        .hasFailed()
                        .getFailure()
                        .rootCause()
                        .hasMessageContaining("fr.insee.rmes.bauhaus.env has an unknown value 'recette'"));
    }

    @Test
    void the_application_refuses_to_start_without_env() {
        new ApplicationContextRunner()
                .withUserConfiguration(TestConfig.class)
                .withPropertyValues("fr.insee.rmes.bauhaus.app-host=http://localhost")
                .run(context -> assertThat(context)
                        .hasFailed()
                        .getFailure()
                        .rootCause()
                        .hasMessageContaining("fr.insee.rmes.bauhaus.env has an unknown value 'null'"));
    }

    @Test
    void should_bind_the_hidden_fields_of_each_form() {
        new ApplicationContextRunner()
                .withUserConfiguration(TestConfig.class)
                .withPropertyValues(
                        "fr.insee.rmes.bauhaus.env=NoAuth",
                        "fr.insee.rmes.bauhaus.hidden-fields.physical-instance=description")
                .run(context -> assertThat(
                                context.getBean(BauhausConfiguration.class).hiddenFields())
                        .containsExactly(Map.entry("physical-instance", List.of("description"))));
    }

    @Test
    void should_hide_no_field_when_none_is_declared() {
        assertThat(configurationWith(null).hiddenFields()).isEmpty();
    }

    private static BauhausConfiguration configurationWith(Map<String, ModuleSettings> modules) {
        return new BauhausConfiguration("NoAuth", false, "http://localhost", modules, "1.0.0", "graph", null);
    }

    @Configuration
    @EnableConfigurationProperties(BauhausConfiguration.class)
    static class TestConfig {}
}
