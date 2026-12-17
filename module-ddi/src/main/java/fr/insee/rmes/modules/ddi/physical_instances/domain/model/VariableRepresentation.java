package fr.insee.rmes.modules.ddi.physical_instances.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record VariableRepresentation(
        @JsonProperty("VariableRole") String variableRole,

        @JsonProperty("ValueRepresentation")
        @JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "$type")
        @JsonSubTypes({
            @JsonSubTypes.Type(value = CodeRepresentation.class, name = CodeRepresentation.TYPE_NAME),
            @JsonSubTypes.Type(value = NumericRepresentation.class, name = NumericRepresentation.TYPE_NAME),
            @JsonSubTypes.Type(value = DateTimeRepresentation.class, name = DateTimeRepresentation.TYPE_NAME),
            @JsonSubTypes.Type(value = TextRepresentation.class, name = TextRepresentation.TYPE_NAME)
        })
        ValueRepresentation valueRepresentation,

        @JsonProperty("MissingValuesReference") Reference missingValuesReference) {}
