package fr.insee.rmes.modules.concepts.concept.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.data.Percentage.withPercentage;

import java.util.List;
import org.junit.jupiter.api.Test;

class ConceptExportSizesTest {

    private static ConceptNotesVolume concept(String id, long notes, long definitionLg1, long definitionLg2) {
        return new ConceptNotesVolume(new ConceptId(id), notes, definitionLg1, definitionLg2);
    }

    @Test
    void a_concept_document_grows_with_the_text_of_all_its_notes() {
        var sizes = ConceptExportSizes.of(List.of(concept("c1", 305_950, 76_338, 76_258)));

        assertThat(sizes.odtWithConcepts()).isCloseTo(196_795L, withPercentage(5));
    }

    @Test
    void the_concepts_archive_holds_one_document_per_concept() {
        var sizes = ConceptExportSizes.of(List.of(concept("c1", 1_039, 294, 235), concept("c2", 936, 209, 158)));

        assertThat(sizes.odtWithConcepts()).isCloseTo(99_301L, withPercentage(5));
    }

    @Test
    void the_list_document_only_shows_the_definition_in_the_chosen_language() {
        var sizes = ConceptExportSizes.of(List.of(concept("c1", 305_950, 76_338, 1_000)));

        assertThat(sizes.odtLg1()).isCloseTo(56_314L, withPercentage(5));
        assertThat(sizes.odtLg2()).isCloseTo(19_300L, withPercentage(5));
    }

    @Test
    void the_spreadsheet_does_not_depend_on_the_notes() {
        var small = ConceptExportSizes.of(List.of(concept("c1", 1_000, 300, 300)));
        var large = ConceptExportSizes.of(List.of(concept("c1", 300_000, 75_000, 75_000)));

        assertThat(small.ods()).isEqualTo(large.ods()).isCloseTo(19_190L, withPercentage(5));
    }

    @Test
    void each_collection_of_a_multiple_export_is_a_document_of_its_own() {
        var members = List.of(concept("c1", 1_039, 294, 235));

        var one = ConceptExportSizes.ofCollections(List.of(members));
        var two = ConceptExportSizes.ofCollections(List.of(members, members));

        assertThat(two.ods()).isEqualTo(2 * one.ods());
        assertThat(two.odtLg1()).isEqualTo(2 * one.odtLg1());
        assertThat(two.odtWithConcepts()).isEqualTo(2 * one.odtWithConcepts());
    }
}
