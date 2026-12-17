package fr.insee.rmes.modules.ddi.physical_instances.domain.model;

public sealed interface ValueRepresentation
        permits CodeRepresentation, NumericRepresentation, DateTimeRepresentation, TextRepresentation {}
