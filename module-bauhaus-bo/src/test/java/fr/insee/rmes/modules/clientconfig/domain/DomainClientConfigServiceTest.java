package fr.insee.rmes.modules.clientconfig.domain;

import static org.assertj.core.api.Assertions.assertThat;

import fr.insee.rmes.modules.clientconfig.domain.model.ClientConfigProperties;
import fr.insee.rmes.modules.clientconfig.domain.model.ModuleConfig;
import fr.insee.rmes.modules.shared_kernel.domain.model.ConfiguredLanguages;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DomainClientConfigServiceTest {

    private DomainClientConfigService domainClientConfigService;

    @BeforeEach
    void setUp() {
        domainClientConfigService = new DomainClientConfigService(
                "http://localhost:3000",
                "350",
                "DG75-L201",
                new ConfiguredLanguages("fr", "en"),
                "NoAuth",
                List.of(new ModuleConfig("concepts", true, true), new ModuleConfig("classifications", true, true)),
                "1.0.0",
                List.of("altLabel"),
                "fr.insee",
                List.of("fr-FR", "en-GB"),
                true,
                Map.of("physical-instance", List.of("description")));
    }

    @Test
    void should_return_init_properties_with_all_fields() {
        ClientConfigProperties properties = domainClientConfigService.getClientConfigProperties();

        assertThat(properties.appHost()).isEqualTo("http://localhost:3000");
        assertThat(properties.defaultContributor()).isEqualTo("DG75-L201");
        assertThat(properties.maxLengthScopeNote()).isEqualTo("350");
        assertThat(properties.lg1()).isEqualTo("fr");
        assertThat(properties.lg2()).isEqualTo("en");
        assertThat(properties.authType()).isEqualTo("NoAuthImpl");
        assertThat(properties.version()).isEqualTo("1.0.0");
        assertThat(properties.defaultAgencyId()).isEqualTo("fr.insee");
        assertThat(properties.modules())
                .containsExactly(
                        new ModuleConfig("concepts", true, true), new ModuleConfig("classifications", true, true));
        assertThat(properties.extraMandatoryFields()).containsExactly("altLabel");
        assertThat(properties.colecticaLangs()).containsExactly("fr-FR", "en-GB");
        assertThat(properties.enableDevTools()).isTrue();
        assertThat(properties.hiddenFields()).containsExactly(Map.entry("physical-instance", List.of("description")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"pre-prod", "prod", "PROD"})
    void should_return_openid_connect_auth_for_production_environments(String env) {
        domainClientConfigService = new DomainClientConfigService(
                "http://localhost:3000",
                "350",
                "DG75-L201",
                new ConfiguredLanguages("fr", "en"),
                env,
                List.of(),
                "1.0.0",
                List.of(),
                "fr.insee",
                List.of(),
                true,
                Map.of());

        ClientConfigProperties properties = domainClientConfigService.getClientConfigProperties();

        assertThat(properties.authType()).isEqualTo("OpenIDConnectAuth");
    }

    @Test
    void should_return_no_auth_impl_for_dev_environment() {
        ClientConfigProperties properties = domainClientConfigService.getClientConfigProperties();

        assertThat(properties.authType()).isEqualTo("NoAuthImpl");
    }
}
