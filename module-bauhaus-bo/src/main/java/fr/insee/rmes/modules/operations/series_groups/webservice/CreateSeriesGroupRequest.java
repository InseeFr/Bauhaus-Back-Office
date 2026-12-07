package fr.insee.rmes.modules.operations.series_groups.webservice;

import static fr.insee.rmes.modules.commons.webservice.ValidationMessages.INVALID_IDENTIFIER;
import static fr.insee.rmes.modules.commons.webservice.ValidationMessages.REQUIRED;

import fr.insee.rmes.modules.operations.series_groups.domain.model.commands.CreateSeriesGroupCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.List;

public record CreateSeriesGroupRequest(
        @NotBlank(message = REQUIRED) @Pattern(regexp = "^[a-zA-Z0-9-_]+$", message = INVALID_IDENTIFIER)
        String id,

        @NotBlank(message = REQUIRED) String prefLabelLg1,
        String prefLabelLg2,
        String descriptionLg1,
        String descriptionLg2,
        @NotBlank(message = REQUIRED) String creator,
        List<String> contributor,
        List<String> series) {

    CreateSeriesGroupCommand toCreateCommand() {
        return new CreateSeriesGroupCommand(
                id, prefLabelLg1, prefLabelLg2, descriptionLg1, descriptionLg2, creator, contributor, series);
    }
}
