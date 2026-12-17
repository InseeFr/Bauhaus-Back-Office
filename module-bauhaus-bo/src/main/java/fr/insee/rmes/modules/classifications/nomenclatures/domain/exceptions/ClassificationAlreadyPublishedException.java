package fr.insee.rmes.modules.classifications.nomenclatures.domain.exceptions;

public class ClassificationAlreadyPublishedException extends Exception {

    private final String id;

    public ClassificationAlreadyPublishedException(String id) {
        super("Classification %s is already published".formatted(id));
        this.id = id;
    }

    public String id() {
        return id;
    }
}
