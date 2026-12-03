package fr.insee.rmes.modules.classifications.nomenclatures.infrastructure.graphdb;

import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassification;
import fr.insee.rmes.utils.DiacriticSorter;
import io.soabase.recordbuilder.core.RecordBuilder;

@RecordBuilder
public record GraphDBPartialClassification(String id, String label, String altLabels)
        implements DiacriticSorter.AppendableLabels<GraphDBPartialClassification>,
                GraphDBPartialClassificationBuilder.With {

    PartialClassification toDomain() {
        return new PartialClassification(id, label, altLabels);
    }
}
