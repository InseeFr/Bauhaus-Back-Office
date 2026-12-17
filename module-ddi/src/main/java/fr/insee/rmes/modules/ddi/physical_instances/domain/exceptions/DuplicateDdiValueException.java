package fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions;

import java.util.Map;

public class DuplicateDdiValueException extends RuntimeException {

    public enum Code {
        DDI_DUPLICATE_VARIABLE_NAME,
        DDI_DUPLICATE_VARIABLE_LABEL,
        DDI_DUPLICATE_CODE_VALUE,
        DDI_DUPLICATE_CATEGORY_LABEL
    }

    private final Code code;

    private final Map<String, String> params;

    private DuplicateDdiValueException(Code code, String message, Map<String, String> params) {
        super(message);
        this.code = code;
        this.params = params;
    }

    public static DuplicateDdiValueException variableName(String value) {
        return new DuplicateDdiValueException(
                Code.DDI_DUPLICATE_VARIABLE_NAME,
                "Several variables of the physical instance are named \"%s\"".formatted(value),
                Map.of("value", value));
    }

    public static DuplicateDdiValueException variableLabel(String value) {
        return new DuplicateDdiValueException(
                Code.DDI_DUPLICATE_VARIABLE_LABEL,
                "Several variables of the physical instance have the label \"%s\"".formatted(value),
                Map.of("value", value));
    }

    public static DuplicateDdiValueException codeValue(String agency, String id, String value) {
        return new DuplicateDdiValueException(
                Code.DDI_DUPLICATE_CODE_VALUE,
                "The code \"%s\" appears several times in the code list %s/%s".formatted(value, agency, id),
                Map.of("agency", agency, "id", id, "value", value));
    }

    public static DuplicateDdiValueException categoryLabel(String agency, String id, String value) {
        return new DuplicateDdiValueException(
                Code.DDI_DUPLICATE_CATEGORY_LABEL,
                "The label \"%s\" appears several times in the code list %s/%s".formatted(value, agency, id),
                Map.of("agency", agency, "id", id, "value", value));
    }

    public Code code() {
        return code;
    }

    public Map<String, String> params() {
        return params;
    }
}
