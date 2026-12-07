package fr.insee.rmes.modules.operations.series_groups.domain.model;

import fr.insee.rmes.modules.operations.series_groups.domain.model.commands.CreateSeriesGroupCommand;
import fr.insee.rmes.modules.operations.series_groups.domain.model.commands.UpdateSeriesGroupCommand;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import java.util.List;

public record SeriesGroup(
        String id,
        String prefLabelLg1,
        String prefLabelLg2,
        String descriptionLg1,
        String descriptionLg2,
        String creator,
        List<String> contributors,
        String validationState,
        String created,
        String modified,
        List<SeriesGroupMember> series) {

    public SeriesGroup {
        contributors = contributors == null ? List.of() : List.copyOf(contributors);
        series = series == null ? List.of() : List.copyOf(series);
    }

    public static SeriesGroup create(CreateSeriesGroupCommand command, String creationDate) {
        return new SeriesGroup(
                command.id(),
                command.prefLabelLg1(),
                command.prefLabelLg2(),
                command.descriptionLg1(),
                command.descriptionLg2(),
                command.creator(),
                command.contributors(),
                ValidationStatus.UNPUBLISHED.getValue(),
                creationDate,
                creationDate,
                members(command.seriesIds()));
    }

    public static SeriesGroup update(
            UpdateSeriesGroupCommand command, ValidationStatus validationStatus, String modificationDate) {
        return new SeriesGroup(
                command.id(),
                command.prefLabelLg1(),
                command.prefLabelLg2(),
                command.descriptionLg1(),
                command.descriptionLg2(),
                command.creator(),
                command.contributors(),
                validationStatus.getValue(),
                command.created(),
                modificationDate,
                members(command.seriesIds()));
    }

    private static List<SeriesGroupMember> members(List<String> seriesIds) {
        return seriesIds == null
                ? List.of()
                : seriesIds.stream().map(SeriesGroupMember::of).toList();
    }
}
