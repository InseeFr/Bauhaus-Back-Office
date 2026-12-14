package fr.insee.rmes.modules.concepts.concept.domain.model;

import java.util.List;

public record ConceptExportSizes(long ods, long odtLg1, long odtLg2, long odtWithConcepts) {

    private static final double COMPRESSED_TEXT_RATIO = 0.485;

    private static final long CONCEPT_DOCUMENT = 49_719;

    private static final long LIST_DOCUMENT = 18_687;
    private static final long LIST_ROW = 109;

    private static final long SPREADSHEET = 19_142;
    private static final long SPREADSHEET_ROW = 48;

    public static ConceptExportSizes of(List<ConceptNotesVolume> concepts) {
        long rows = concepts.size();
        long notes = concepts.stream().mapToLong(ConceptNotesVolume::notes).sum();
        long definitionsLg1 =
                concepts.stream().mapToLong(ConceptNotesVolume::definitionLg1).sum();
        long definitionsLg2 =
                concepts.stream().mapToLong(ConceptNotesVolume::definitionLg2).sum();
        return new ConceptExportSizes(
                SPREADSHEET + SPREADSHEET_ROW * rows,
                LIST_DOCUMENT + LIST_ROW * rows + compressed(definitionsLg1),
                LIST_DOCUMENT + LIST_ROW * rows + compressed(definitionsLg2),
                CONCEPT_DOCUMENT * rows + compressed(notes));
    }

    public static ConceptExportSizes ofCollections(List<List<ConceptNotesVolume>> collections) {
        return collections.stream()
                .map(ConceptExportSizes::of)
                .reduce(new ConceptExportSizes(0, 0, 0, 0), ConceptExportSizes::plus);
    }

    private ConceptExportSizes plus(ConceptExportSizes other) {
        return new ConceptExportSizes(
                ods + other.ods, odtLg1 + other.odtLg1, odtLg2 + other.odtLg2, odtWithConcepts + other.odtWithConcepts);
    }

    private static long compressed(long textBytes) {
        return Math.round(textBytes * COMPRESSED_TEXT_RATIO);
    }
}
