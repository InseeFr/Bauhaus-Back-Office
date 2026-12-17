package fr.insee.rmes.modules.operations.msd.webservice.response;

import fr.insee.rmes.modules.operations.msd.domain.model.MetadataReportExportSize;

public record MetadataReportExportSizeResponse(long bytes, int documentsOfUnknownSize) {

    public static MetadataReportExportSizeResponse fromDomain(MetadataReportExportSize size) {
        return new MetadataReportExportSizeResponse(size.bytes(), size.documentsOfUnknownSize());
    }
}
