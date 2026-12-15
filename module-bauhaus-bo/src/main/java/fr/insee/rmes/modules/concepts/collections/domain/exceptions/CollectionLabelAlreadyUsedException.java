package fr.insee.rmes.modules.concepts.collections.domain.exceptions;

public class CollectionLabelAlreadyUsedException extends RuntimeException {
    public CollectionLabelAlreadyUsedException(String message) {
        super(message);
    }
}
