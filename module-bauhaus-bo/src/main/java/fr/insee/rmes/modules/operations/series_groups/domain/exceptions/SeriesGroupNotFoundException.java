package fr.insee.rmes.modules.operations.series_groups.domain.exceptions;

public class SeriesGroupNotFoundException extends Exception {

    private final String id;

    public SeriesGroupNotFoundException(String id) {
        super("Series group %s doesn't exist".formatted(id));
        this.id = id;
    }

    public String id() {
        return id;
    }
}
