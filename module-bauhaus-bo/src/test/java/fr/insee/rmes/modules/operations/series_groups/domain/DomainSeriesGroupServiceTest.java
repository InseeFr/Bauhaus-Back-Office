package fr.insee.rmes.modules.operations.series_groups.domain;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import fr.insee.rmes.modules.operations.series_groups.domain.model.PartialSeriesGroup;
import fr.insee.rmes.modules.operations.series_groups.domain.model.SeriesGroup;
import fr.insee.rmes.modules.operations.series_groups.domain.port.serverside.SeriesGroupRepository;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class DomainSeriesGroupServiceTest {

    @Test
    void should_neutralize_line_breaks_of_the_validated_group_id_in_the_log() throws Exception {
        String forgedId = "g1001\r\nFORGED LOG LINE";
        UnpublishedGroupsRepository repository = new UnpublishedGroupsRepository();
        DomainSeriesGroupService service = new DomainSeriesGroupService(repository, Clock.systemUTC());

        Logger logger = (Logger) LoggerFactory.getLogger(DomainSeriesGroupService.class);
        ListAppender<ILoggingEvent> logs = new ListAppender<>();
        logs.start();
        logger.addAppender(logs);
        try {
            service.validateSeriesGroup(forgedId);

            assertThat(repository.published).containsExactly(forgedId);
            assertThat(logs.list)
                    .filteredOn(event -> event.getLevel() == Level.INFO)
                    .singleElement()
                    .satisfies(event -> assertThat(event.getFormattedMessage())
                            .doesNotContain("\r", "\n")
                            .contains("g1001__FORGED LOG LINE"));
        } finally {
            logger.detachAppender(logs);
        }
    }

    private static final class UnpublishedGroupsRepository implements SeriesGroupRepository {
        final List<String> published = new ArrayList<>();

        @Override
        public List<PartialSeriesGroup> findAll() {
            return List.of();
        }

        @Override
        public Optional<SeriesGroup> findById(String id) {
            return Optional.empty();
        }

        @Override
        public boolean exists(String id) {
            return true;
        }

        @Override
        public ValidationStatus getValidationStatus(String id) {
            return ValidationStatus.UNPUBLISHED;
        }

        @Override
        public void save(SeriesGroup group) {}

        @Override
        public void publish(String id) {
            published.add(id);
        }

        @Override
        public List<PartialSeriesGroup> findGroupsOfSeries(String seriesId) {
            return List.of();
        }

        @Override
        public void replaceGroupsOfSeries(String seriesId, List<String> groupIds) {}
    }
}
