package fr.insee.rmes.modules.classifications.families;

import fr.insee.rmes.modules.classifications.families.domain.DomainClassificationFamiliesService;
import fr.insee.rmes.modules.classifications.families.domain.port.clientside.ClassificationFamiliesService;
import fr.insee.rmes.modules.classifications.families.domain.port.serverside.ClassificationFamiliesRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClassificationFamiliesConfiguration {
    @Bean
    ClassificationFamiliesService classificationFamiliesService(ClassificationFamiliesRepository repository) {
        return new DomainClassificationFamiliesService(repository);
    }
}
