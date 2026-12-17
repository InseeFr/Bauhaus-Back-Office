package fr.insee.rmes.modules.operations.series_groups.domain.port.serverside;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.commons.hexagonal.ServerSidePort;
import fr.insee.rmes.modules.operations.series_groups.domain.model.PartialSeriesGroup;
import fr.insee.rmes.modules.operations.series_groups.domain.model.SeriesGroup;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import java.util.List;
import java.util.Optional;

@ServerSidePort
public interface SeriesGroupRepository {
    List<PartialSeriesGroup> findAll() throws RmesException;

    Optional<SeriesGroup> findById(String id) throws RmesException;

    boolean exists(String id) throws RmesException;

    ValidationStatus getValidationStatus(String id) throws RmesException;

    void save(SeriesGroup group) throws RmesException;

    void publish(String id) throws RmesException;

    List<PartialSeriesGroup> findGroupsOfSeries(String seriesId) throws RmesException;

    void replaceGroupsOfSeries(String seriesId, List<String> groupIds) throws RmesException;
}
