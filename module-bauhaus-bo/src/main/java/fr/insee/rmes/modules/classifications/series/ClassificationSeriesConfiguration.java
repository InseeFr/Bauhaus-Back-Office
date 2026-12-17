package fr.insee.rmes.modules.classifications.series;

import fr.insee.rmes.modules.classifications.series.domain.DomainClassificationSeriesService;
import fr.insee.rmes.modules.classifications.series.domain.port.clientside.ClassificationSeriesService;
import fr.insee.rmes.modules.classifications.series.domain.port.serverside.ClassificationSeriesRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClassificationSeriesConfiguration {
    @Bean
    ClassificationSeriesService classificationSeriesService(ClassificationSeriesRepository repository) {
        return new DomainClassificationSeriesService(repository);
    }
}
