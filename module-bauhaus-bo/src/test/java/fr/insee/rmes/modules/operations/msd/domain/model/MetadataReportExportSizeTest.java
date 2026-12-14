package fr.insee.rmes.modules.operations.msd.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Percentage.withPercentage;

import fr.insee.rmes.modules.operations.msd.domain.model.commands.MetadataExportRequest;
import java.util.List;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class MetadataReportExportSizeTest {

    private static final MetadataReportVolume LARGE = new MetadataReportVolume(207_311, 208_139, List.of());

    private static MetadataExportRequest request(boolean emptyMas, boolean lg1, boolean lg2, boolean documents) {
        return new MetadataExportRequest("1998", emptyMas, lg1, lg2, documents);
    }

    @Test
    void the_document_grows_with_the_text_of_the_selected_languages() {
        assertThat(MetadataReportExportSize.estimate(LARGE, request(true, true, true, false))
                        .bytes())
                .isCloseTo(220_571L, withPercentage(5));
        assertThat(MetadataReportExportSize.estimate(LARGE, request(true, true, false, false))
                        .bytes())
                .isCloseTo(119_573L, withPercentage(5));
        assertThat(MetadataReportExportSize.estimate(LARGE, request(false, false, true, false))
                        .bytes())
                .isCloseTo(119_239L, withPercentage(5));
    }

    @Test
    void an_almost_empty_report_weighs_its_template() {
        var small = new MetadataReportVolume(154, 140, List.of());

        assertThat(MetadataReportExportSize.estimate(small, request(true, true, true, false))
                        .bytes())
                .isCloseTo(20_221L, withPercentage(10));
    }

    @Test
    void the_archive_adds_the_known_size_of_each_attached_document() {
        var withDocuments = new MetadataReportVolume(
                207_311, 208_139, List.of(OptionalLong.of(1_000_000), OptionalLong.of(500_000)));

        long withoutDocuments = MetadataReportExportSize.estimate(withDocuments, request(true, true, true, false))
                .bytes();
        var archive = MetadataReportExportSize.estimate(withDocuments, request(true, true, true, true));

        assertThat(archive.bytes()).isEqualTo(withoutDocuments + 1_500_000);
        assertThat(archive.documentsOfUnknownSize()).isZero();
    }

    @Test
    void documents_of_unknown_size_are_counted_and_estimated_at_the_average_known_size() {
        var withDocuments = new MetadataReportVolume(
                207_311, 208_139, List.of(OptionalLong.of(1_000_000), OptionalLong.of(500_000), OptionalLong.empty()));

        long withoutDocuments = MetadataReportExportSize.estimate(withDocuments, request(true, true, true, false))
                .bytes();
        var archive = MetadataReportExportSize.estimate(withDocuments, request(true, true, true, true));

        assertThat(archive.bytes()).isEqualTo(withoutDocuments + 1_500_000 + 750_000);
        assertThat(archive.documentsOfUnknownSize()).isEqualTo(1);
    }

    @Test
    void documents_of_unknown_size_add_nothing_when_no_size_is_known() {
        var withDocuments = new MetadataReportVolume(207_311, 208_139, List.of(OptionalLong.empty()));

        long withoutDocuments = MetadataReportExportSize.estimate(withDocuments, request(true, true, true, false))
                .bytes();
        var archive = MetadataReportExportSize.estimate(withDocuments, request(true, true, true, true));

        assertThat(archive.bytes()).isEqualTo(withoutDocuments);
        assertThat(archive.documentsOfUnknownSize()).isEqualTo(1);
    }

    @Test
    void attached_documents_are_ignored_when_they_are_not_exported() {
        var withDocuments = new MetadataReportVolume(207_311, 208_139, List.of(OptionalLong.empty()));

        var document = MetadataReportExportSize.estimate(withDocuments, request(true, true, true, false));

        assertThat(document.documentsOfUnknownSize()).isZero();
        assertThat(document.bytes())
                .isEqualTo(MetadataReportExportSize.estimate(LARGE, request(true, true, true, false))
                        .bytes());
    }
}
