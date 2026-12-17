package fr.insee.rmes.modules.clientconfig.domain;

import fr.insee.rmes.modules.clientconfig.domain.model.ClientConfigProperties;
import fr.insee.rmes.modules.clientconfig.domain.model.ModuleConfig;
import fr.insee.rmes.modules.clientconfig.domain.port.clientside.ClientConfigService;
import fr.insee.rmes.modules.shared_kernel.domain.model.AuthenticationMode;
import fr.insee.rmes.modules.shared_kernel.domain.model.ConfiguredLanguages;
import java.util.List;
import java.util.Map;

public class DomainClientConfigService implements ClientConfigService {

    private final String appHost;
    private final String maxLengthScopeNote;
    private final String defaultContributor;
    private final ConfiguredLanguages languages;
    private final String env;
    private final List<ModuleConfig> modules;
    private final String version;
    private final List<String> extraMandatoryFields;
    private final String defaultAgencyId;
    private final List<String> colecticaLangs;
    private final boolean enableDevTools;
    private final Map<String, List<String>> hiddenFields;

    public DomainClientConfigService(
            String appHost,
            String maxLengthScopeNote,
            String defaultContributor,
            ConfiguredLanguages languages,
            String env,
            List<ModuleConfig> modules,
            String version,
            List<String> extraMandatoryFields,
            String defaultAgencyId,
            List<String> colecticaLangs,
            boolean enableDevTools,
            Map<String, List<String>> hiddenFields) {
        this.appHost = appHost;
        this.maxLengthScopeNote = maxLengthScopeNote;
        this.defaultContributor = defaultContributor;
        this.languages = languages;
        this.env = env;
        this.modules = modules;
        this.version = version;
        this.extraMandatoryFields = extraMandatoryFields;
        this.defaultAgencyId = defaultAgencyId;
        this.colecticaLangs = colecticaLangs;
        this.enableDevTools = enableDevTools;
        this.hiddenFields = hiddenFields;
    }

    @Override
    public ClientConfigProperties getClientConfigProperties() {
        return new ClientConfigProperties(
                appHost,
                defaultContributor,
                maxLengthScopeNote,
                languages.lg1(),
                languages.lg2(),
                getAuthType(env),
                modules,
                version,
                extraMandatoryFields,
                defaultAgencyId,
                colecticaLangs,
                enableDevTools,
                hiddenFields);
    }

    private String getAuthType(String env) {
        return switch (AuthenticationMode.fromEnv(env)) {
            case OIDC -> "OpenIDConnectAuth";
            case DEV -> "NoAuthImpl";
        };
    }
}
