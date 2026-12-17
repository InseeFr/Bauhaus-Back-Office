package fr.insee.rmes.modules.classifications.nomenclatures;

import fr.insee.rmes.modules.classifications.nomenclatures.domain.DomainClassificationItemsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.DomainClassificationLevelsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.DomainClassificationsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationItemsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationLevelsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.serverside.ClassificationItemsRepository;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.serverside.ClassificationLevelsRepository;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.serverside.ClassificationsRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClassificationsConfiguration {
    @Bean
    ClassificationsService classificationsService(ClassificationsRepository repository) {
        return new DomainClassificationsService(repository);
    }

    @Bean
    ClassificationLevelsService classificationLevelsService(ClassificationLevelsRepository repository) {
        return new DomainClassificationLevelsService(repository);
    }

    @Bean
    ClassificationItemsService classificationItemsService(ClassificationItemsRepository repository) {
        return new DomainClassificationItemsService(repository);
    }
}
