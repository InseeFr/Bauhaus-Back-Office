package fr.insee.rmes.modules.classifications.correspondences;

import fr.insee.rmes.modules.classifications.correspondences.domain.DomainClassificationCorrespondencesService;
import fr.insee.rmes.modules.classifications.correspondences.domain.port.clientside.ClassificationCorrespondencesService;
import fr.insee.rmes.modules.classifications.correspondences.domain.port.serverside.ClassificationCorrespondencesRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClassificationCorrespondencesConfiguration {
    @Bean
    ClassificationCorrespondencesService classificationCorrespondencesService(
            ClassificationCorrespondencesRepository repository) {
        return new DomainClassificationCorrespondencesService(repository);
    }
}
