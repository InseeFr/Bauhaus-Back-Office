package fr.insee.rmes.modules.classifications.nomenclatures.domain.exceptions;

public class ClassificationNotFoundException extends Exception {

    private final String id;

    public ClassificationNotFoundException(String id) {
        super("Classification %s not found".formatted(id));
        this.id = id;
    }

    public String id() {
        return id;
    }
}
