package fr.insee.rmes.modules.operations.series_groups.domain.exceptions;

public class SeriesGroupAlreadyExistsException extends Exception {

    private final String id;

    public SeriesGroupAlreadyExistsException(String id) {
        super("Series group %s already exists".formatted(id));
        this.id = id;
    }

    public String id() {
        return id;
    }
}
