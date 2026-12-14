package fr.insee.rmes.modules.operations.msd.domain.model;

import java.util.List;
import java.util.OptionalLong;

public record MetadataReportVolume(long textLg1, long textLg2, List<OptionalLong> documentSizes) {

    public MetadataReportVolume {
        documentSizes = List.copyOf(documentSizes);
    }
}
