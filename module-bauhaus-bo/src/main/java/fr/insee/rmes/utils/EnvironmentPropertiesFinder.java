package fr.insee.rmes.utils;

import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausUriBuilder;
import java.util.Optional;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public record EnvironmentPropertiesFinder(Environment environment) implements BauhausUriBuilder.PropertiesFinder {

    public Optional<String> findByName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(this.environment.getProperty(name));
    }
}
