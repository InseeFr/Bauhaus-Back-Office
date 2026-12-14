package fr.insee.rmes.modules.concepts.collections;

import fr.insee.rmes.modules.concepts.collections.domain.DomainCollectionsService;
import fr.insee.rmes.modules.concepts.collections.domain.port.clientside.CollectionsService;
import fr.insee.rmes.modules.concepts.collections.domain.port.serverside.CollectionsRepository;
import fr.insee.rmes.modules.concepts.concept.domain.port.serverside.ConceptsRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CollectionsConfiguration {
    @Bean
    CollectionsService getCollectionService(CollectionsRepository repository, ConceptsRepository conceptsRepository) {
        return new DomainCollectionsService(repository, conceptsRepository);
    }
}
