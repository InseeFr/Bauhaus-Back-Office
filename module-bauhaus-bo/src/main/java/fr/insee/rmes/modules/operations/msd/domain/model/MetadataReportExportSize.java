package fr.insee.rmes.modules.operations.msd.domain.model;

import fr.insee.rmes.modules.operations.msd.domain.model.commands.MetadataExportRequest;
import java.util.LongSummaryStatistics;
import java.util.OptionalLong;

public record MetadataReportExportSize(long bytes, int documentsOfUnknownSize) {

    private static final long TEMPLATE = 18_481;
    private static final long EMPTY_RUBRICS = 1_447;
    private static final long SECOND_LANGUAGE = 1_474;
    private static final double COMPRESSED_TEXT_RATIO = 0.477;

    public static MetadataReportExportSize estimate(MetadataReportVolume volume, MetadataExportRequest request) {
        long text = (request.lg1() ? volume.textLg1() : 0) + (request.lg2() ? volume.textLg2() : 0);
        long document = TEMPLATE
                + (request.includeEmptyMas() ? EMPTY_RUBRICS : 0)
                + (request.lg1() && request.lg2() ? SECOND_LANGUAGE : 0)
                + Math.round(text * COMPRESSED_TEXT_RATIO);
        if (!request.includeDocuments()) {
            return new MetadataReportExportSize(document, 0);
        }
        LongSummaryStatistics known = volume.documentSizes().stream()
                .filter(OptionalLong::isPresent)
                .mapToLong(OptionalLong::getAsLong)
                .summaryStatistics();
        int unknown = volume.documentSizes().size() - (int) known.getCount();
        long guessed = Math.round(known.getAverage() * unknown);
        return new MetadataReportExportSize(document + known.getSum() + guessed, unknown);
    }
}
