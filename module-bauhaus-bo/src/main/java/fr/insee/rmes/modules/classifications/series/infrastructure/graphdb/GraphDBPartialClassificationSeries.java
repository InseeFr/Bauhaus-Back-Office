package fr.insee.rmes.modules.classifications.series.infrastructure.graphdb;

import fr.insee.rmes.modules.classifications.series.domain.model.PartialClassificationSeries;
import fr.insee.rmes.utils.DiacriticSorter;
import io.soabase.recordbuilder.core.RecordBuilder;

@RecordBuilder
public record GraphDBPartialClassificationSeries(String id, String label, String altLabels)
        implements DiacriticSorter.AppendableLabels<GraphDBPartialClassificationSeries>,
                GraphDBPartialClassificationSeriesBuilder.With {

    PartialClassificationSeries toDomain() {
        return new PartialClassificationSeries(id, label, altLabels);
    }
}
