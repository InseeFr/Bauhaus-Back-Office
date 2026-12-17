package fr.insee.rmes.modules.operations.series_groups.domain.port.clientside;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.commons.hexagonal.ClientSidePort;
import fr.insee.rmes.modules.operations.series_groups.domain.exceptions.SeriesGroupAlreadyExistsException;
import fr.insee.rmes.modules.operations.series_groups.domain.exceptions.SeriesGroupAlreadyPublishedException;
import fr.insee.rmes.modules.operations.series_groups.domain.exceptions.SeriesGroupNotFoundException;
import fr.insee.rmes.modules.operations.series_groups.domain.model.PartialSeriesGroup;
import fr.insee.rmes.modules.operations.series_groups.domain.model.SeriesGroup;
import fr.insee.rmes.modules.operations.series_groups.domain.model.commands.CreateSeriesGroupCommand;
import fr.insee.rmes.modules.operations.series_groups.domain.model.commands.UpdateSeriesGroupCommand;
import java.util.List;

@ClientSidePort
public interface SeriesGroupService {
    List<PartialSeriesGroup> getSeriesGroups() throws RmesException;

    SeriesGroup getSeriesGroup(String id) throws RmesException, SeriesGroupNotFoundException;

    String createSeriesGroup(CreateSeriesGroupCommand command) throws RmesException, SeriesGroupAlreadyExistsException;

    void updateSeriesGroup(UpdateSeriesGroupCommand command) throws RmesException, SeriesGroupNotFoundException;

    void validateSeriesGroup(String id)
            throws RmesException, SeriesGroupNotFoundException, SeriesGroupAlreadyPublishedException;

    List<PartialSeriesGroup> getGroupsOfSeries(String seriesId) throws RmesException;

    void setGroupsOfSeries(String seriesId, List<String> groupIds) throws RmesException;
}
