package fr.insee.rmes.modules.operations.series_groups.webservice;

import static fr.insee.rmes.modules.commons.webservice.ValidationMessages.REQUIRED;

import fr.insee.rmes.modules.operations.series_groups.domain.model.commands.UpdateSeriesGroupCommand;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

public record SeriesGroupRequest(
        @NotBlank(message = REQUIRED) String prefLabelLg1,
        String prefLabelLg2,
        String descriptionLg1,
        String descriptionLg2,
        @NotBlank(message = REQUIRED) String creator,
        List<String> contributor,
        List<String> series,
        String created) {

    UpdateSeriesGroupCommand toUpdateCommand(String id) {
        return new UpdateSeriesGroupCommand(
                id, prefLabelLg1, prefLabelLg2, descriptionLg1, descriptionLg2, creator, contributor, series, created);
    }
}
