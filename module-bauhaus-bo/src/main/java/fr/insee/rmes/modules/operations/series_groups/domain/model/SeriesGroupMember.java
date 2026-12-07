package fr.insee.rmes.modules.operations.series_groups.domain.model;

public record SeriesGroupMember(String id, String labelLg1, String labelLg2) {

    public static SeriesGroupMember of(String id) {
        return new SeriesGroupMember(id, null, null);
    }
}
