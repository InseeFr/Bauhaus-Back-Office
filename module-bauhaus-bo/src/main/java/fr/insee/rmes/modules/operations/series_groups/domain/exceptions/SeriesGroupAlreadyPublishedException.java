package fr.insee.rmes.modules.operations.series_groups.domain.exceptions;

public class SeriesGroupAlreadyPublishedException extends Exception {

    private final String id;

    public SeriesGroupAlreadyPublishedException(String id) {
        super("Series group %s is already published".formatted(id));
        this.id = id;
    }

    public String id() {
        return id;
    }
}
