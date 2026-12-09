package fr.insee.rmes.modules.archfixtures.domain.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record JacksonAnnotatedModel(@JsonProperty("id") String id) {}
