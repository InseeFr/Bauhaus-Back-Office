package fr.insee.rmes.modules.operations.series_groups;

import fr.insee.rmes.modules.operations.series_groups.domain.DomainSeriesGroupService;
import fr.insee.rmes.modules.operations.series_groups.domain.port.clientside.SeriesGroupService;
import fr.insee.rmes.modules.operations.series_groups.domain.port.serverside.SeriesGroupRepository;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SeriesGroupsConfiguration {
    @Bean
    SeriesGroupService seriesGroupService(SeriesGroupRepository seriesGroupRepository) {
        return new DomainSeriesGroupService(seriesGroupRepository, Clock.systemDefaultZone());
    }
}
