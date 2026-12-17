package fr.insee.rmes.modules.concepts.legacy.model;

import fr.insee.rmes.utils.DiacriticSorter;
import io.soabase.recordbuilder.core.RecordBuilder;

@RecordBuilder
public record PartialConcept(String id, String label, String altLabel)
        implements DiacriticSorter.AppendableLabel<PartialConcept>, PartialConceptBuilder.With {}
