package fr.insee.rmes.modules.operations.series_groups.domain.model.commands;

import java.util.List;

public record UpdateSeriesGroupCommand(
        String id,
        String prefLabelLg1,
        String prefLabelLg2,
        String descriptionLg1,
        String descriptionLg2,
        String creator,
        List<String> contributors,
        List<String> seriesIds,
        String created) {}
