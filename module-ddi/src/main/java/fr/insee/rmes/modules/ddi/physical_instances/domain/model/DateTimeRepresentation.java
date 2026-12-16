package fr.insee.rmes.modules.ddi.physical_instances.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record DateTimeRepresentation(
        @JsonProperty("DateTypeCode") CodeValue dateTypeCode,
        @JsonProperty("DateFieldFormat") String dateFieldFormat) implements ValueRepresentation {

    public static final String TYPE_NAME = "DateTimeRepresentationBaseType";
}
