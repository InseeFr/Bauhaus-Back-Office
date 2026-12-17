package fr.insee.rmes.modules.operations.series_groups.domain;

import static fr.insee.rmes.domain.logging.LogSanitizer.forLog;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.operations.series_groups.domain.exceptions.SeriesGroupAlreadyExistsException;
import fr.insee.rmes.modules.operations.series_groups.domain.exceptions.SeriesGroupAlreadyPublishedException;
import fr.insee.rmes.modules.operations.series_groups.domain.exceptions.SeriesGroupNotFoundException;
import fr.insee.rmes.modules.operations.series_groups.domain.model.PartialSeriesGroup;
import fr.insee.rmes.modules.operations.series_groups.domain.model.SeriesGroup;
import fr.insee.rmes.modules.operations.series_groups.domain.model.commands.CreateSeriesGroupCommand;
import fr.insee.rmes.modules.operations.series_groups.domain.model.commands.UpdateSeriesGroupCommand;
import fr.insee.rmes.modules.operations.series_groups.domain.port.clientside.SeriesGroupService;
import fr.insee.rmes.modules.operations.series_groups.domain.port.serverside.SeriesGroupRepository;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DomainSeriesGroupService implements SeriesGroupService {
    private static final Logger logger = LoggerFactory.getLogger(DomainSeriesGroupService.class);

    private final SeriesGroupRepository repository;
    private final Clock clock;

    public DomainSeriesGroupService(SeriesGroupRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public List<PartialSeriesGroup> getSeriesGroups() throws RmesException {
        return repository.findAll();
    }

    @Override
    public SeriesGroup getSeriesGroup(String id) throws RmesException, SeriesGroupNotFoundException {
        return repository.findById(id).orElseThrow(() -> new SeriesGroupNotFoundException(id));
    }

    @Override
    public String createSeriesGroup(CreateSeriesGroupCommand command)
            throws RmesException, SeriesGroupAlreadyExistsException {
        if (repository.exists(command.id())) {
            throw new SeriesGroupAlreadyExistsException(command.id());
        }
        repository.save(SeriesGroup.create(command, now()));
        logger.info("Create series group : {}", forLog(command.id()));
        return command.id();
    }

    @Override
    public void updateSeriesGroup(UpdateSeriesGroupCommand command) throws RmesException, SeriesGroupNotFoundException {
        if (!repository.exists(command.id())) {
            throw new SeriesGroupNotFoundException(command.id());
        }
        repository.save(SeriesGroup.update(command, nextValidationStatus(command.id()), now()));
        logger.info("Update series group : {}", forLog(command.id()));
    }

    @Override
    public void validateSeriesGroup(String id)
            throws RmesException, SeriesGroupNotFoundException, SeriesGroupAlreadyPublishedException {
        if (!repository.exists(id)) {
            throw new SeriesGroupNotFoundException(id);
        }
        if (repository.getValidationStatus(id) == ValidationStatus.VALIDATED) {
            throw new SeriesGroupAlreadyPublishedException(id);
        }
        repository.publish(id);
        logger.info("Validate series group : {}", forLog(id));
    }

    @Override
    public List<PartialSeriesGroup> getGroupsOfSeries(String seriesId) throws RmesException {
        return repository.findGroupsOfSeries(seriesId);
    }

    @Override
    public void setGroupsOfSeries(String seriesId, List<String> groupIds) throws RmesException {
        repository.replaceGroupsOfSeries(seriesId, groupIds == null ? List.of() : groupIds);
    }

    private ValidationStatus nextValidationStatus(String id) throws RmesException {
        return repository.getValidationStatus(id) == ValidationStatus.UNPUBLISHED
                ? ValidationStatus.UNPUBLISHED
                : ValidationStatus.MODIFIED;
    }

    private String now() {
        return LocalDateTime.now(clock).toString();
    }
}
