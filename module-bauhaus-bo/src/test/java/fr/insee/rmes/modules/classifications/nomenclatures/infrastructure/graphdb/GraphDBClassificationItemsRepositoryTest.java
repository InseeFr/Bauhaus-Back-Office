package fr.insee.rmes.modules.classifications.nomenclatures.infrastructure.graphdb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.config.BauhausIriFactoryStub;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.RmesBadRequestException;
import fr.insee.rmes.graphdb.ontologies.INSEE;
import fr.insee.rmes.graphdb.ontologies.PAV;
import fr.insee.rmes.graphdb.ontologies.XKOS;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItem;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.vocabulary.DCTERMS;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GraphDBClassificationItemsRepositoryTest {

    @Mock
    RepositoryGestion repositoryGestion;

    @InjectMocks
    GraphDBClassificationItemsRepository classificationItemRepository;

    @Spy
    BauhausLanguagesProperties languages = new BauhausLanguagesProperties("fr", "en");

    @Mock
    ClassificationNoteWriter classificationNoteService;

    @Mock
    ClassificationItemsQueries classificationItemsQueries;

    @Mock
    ClassificationsQueries classificationsQueries;

    @Spy
    BauhausIriFactory iriFactory = BauhausIriFactoryStub.stub("");

    @Test
    void should_throw_exception_if_pref_label_lg1_null() {
        ClassificationItem item = new ClassificationItem();
        item.setId("1");
        item.setPrefLabelLg2("label2");
        item.setDefinitionLg1("<p>Definition Lg1</p>");
        item.setDefinitionLg1Uri("http://definition-lg1");

        assertUpdateRejectedBecauseMissing(item, "prefLabelLg1");
    }

    @Test
    void should_throw_exception_if_pref_label_lg2_null() {

        ClassificationItem item = new ClassificationItem();
        item.setId("1");
        item.setPrefLabelLg1("label1");
        item.setDefinitionLg1("<p>Definition Lg1</p>");
        item.setDefinitionLg1Uri("http://definition-lg1");

        assertUpdateRejectedBecauseMissing(item, "prefLabelLg2");
    }

    @Test
    void should_add_notes() throws RmesException {

        ClassificationItem item = labelledItem();
        item.setDefinitionLg1("Definition Lg1");
        item.setDefinitionLg1Uri("http://definition-lg1");

        classificationItemRepository.updateClassificationItem(item, "http://uri", "1");
        verify(classificationNoteService).addNotes(any(), eq("http://definition-lg1"), eq("Definition Lg1"), any());
    }

    @Test
    void should_write_the_validity_dates_of_each_language_of_the_note() throws RmesException {
        ClassificationItem item = labelledItem();
        item.setDefinitionLg1Uri("http://definition-lg1");
        item.setDefinitionLg2Uri("http://definition-lg2");
        item.setDefinitionLg1ValidFrom("2020-01-01");
        item.setDefinitionLg1ValidUntil("2024-12-31");
        item.setDefinitionLg2ValidFrom("2021-06-01");

        classificationItemRepository.updateClassificationItem(item, "http://uri", "1");

        verify(classificationNoteService)
                .addValidity(any(), eq("http://definition-lg1"), eq("2020-01-01"), eq("2024-12-31"), any());
        verify(classificationNoteService)
                .addValidity(any(), eq("http://definition-lg2"), eq("2021-06-01"), isNull(), any());
    }

    @Test
    void should_create_the_missing_language_of_a_note_next_to_its_translated_sibling() throws RmesException {
        ClassificationItem item = labelledItem();
        item.setAdditionalContentNoteLg1Uri("http://bauhaus/codes/naf2025/sousClasse/99.00Y/noteContenuLimite/v2/fr");
        item.setAdditionalContentNoteLg1("Contenu limite");
        item.setAdditionalContentNoteLg2("Additional content");
        item.setAdditionalContentNoteLg2ValidFrom("2025-01-01");

        classificationItemRepository.updateClassificationItem(item, "http://uri", "1");

        String created = "http://bauhaus/codes/naf2025/sousClasse/99.00Y/noteContenuLimite/v1/en";
        IRI note = RdfTriples.iriAsIs(created);
        Model model = capturedModel();
        assertThat(model.contains(RdfTriples.iriAsIs("http://uri"), XKOS.ADDITIONAL_CONTENT_NOTE, note))
                .isTrue();
        assertThat(model.contains(note, RDF.TYPE, XKOS.EXPLANATORY_NOTE)).isTrue();
        assertThat(model.contains(note, PAV.VERSION, RdfTriples.integer("1"))).isTrue();
        assertThat(model.contains(note, INSEE.CONCEPT_VERSION, RdfTriples.integer("1")))
                .isTrue();
        assertThat(model.contains(note, DCTERMS.LANGUAGE, RdfTriples.language("en")))
                .isTrue();
        verify(classificationNoteService).addNotes(any(), eq(created), eq("Additional content"), any());
        verify(classificationNoteService).addValidity(any(), eq(created), eq("2025-01-01"), isNull(), any());
    }

    @Test
    void should_not_create_the_missing_language_when_the_sibling_iri_carries_no_language() throws RmesException {
        ClassificationItem item = labelledItem();
        item.setDefinitionLg1Uri("http://bauhaus/codes/pcs2020/1/1/noteGenerale/v1");
        item.setDefinitionLg1("Note générale");
        item.setDefinitionLg2("General note");

        classificationItemRepository.updateClassificationItem(item, "http://uri", "1");

        assertThat(capturedModel().filter(null, RDF.TYPE, XKOS.EXPLANATORY_NOTE))
                .isEmpty();
    }

    @Test
    void should_not_create_the_missing_language_without_text() throws RmesException {
        ClassificationItem item = labelledItem();
        item.setExclusionNoteLg1Uri("http://bauhaus/codes/naf2025/sousClasse/99.00Y/noteExclusion/v1/fr");
        item.setExclusionNoteLg1("Exclusion");

        classificationItemRepository.updateClassificationItem(item, "http://uri", "1");

        assertThat(capturedModel().filter(null, RDF.TYPE, XKOS.EXPLANATORY_NOTE))
                .isEmpty();
    }

    @Test
    void should_mark_item_as_modified_when_updating_already_published_item() throws RmesException {
        ClassificationItem item = labelledItem();
        givenCurrentValidationState(ValidationStatus.VALIDATED);

        classificationItemRepository.updateClassificationItem(item, "http://uri", "1");

        assertThat(validationStateOfCapturedModel()).isEqualTo(ValidationStatus.MODIFIED.getValue());
    }

    @Test
    void should_mark_item_as_unpublished_when_updating_never_published_item() throws RmesException {
        ClassificationItem item = labelledItem();
        givenCurrentValidationState(ValidationStatus.UNPUBLISHED);

        classificationItemRepository.updateClassificationItem(item, "http://uri", "1");

        assertThat(validationStateOfCapturedModel()).isEqualTo(ValidationStatus.UNPUBLISHED.getValue());
    }

    private void assertUpdateRejectedBecauseMissing(ClassificationItem item, String property) {
        RmesException exception = assertThrows(
                RmesBadRequestException.class,
                () -> classificationItemRepository.updateClassificationItem(item, "http://uri", "1"));
        assertThat(exception.getDetails()).contains("The property " + property + " is required");
    }

    private static ClassificationItem labelledItem() {
        ClassificationItem item = new ClassificationItem();
        item.setId("1");
        item.setPrefLabelLg1("label1");
        item.setPrefLabelLg2("label2");
        return item;
    }

    private void givenCurrentValidationState(ValidationStatus state) throws RmesException {
        when(repositoryGestion.getResponseAsObject(any()))
                .thenReturn(new JSONObject().put("validationState", state.getValue()));
    }

    private Model capturedModel() throws RmesException {
        ArgumentCaptor<Model> modelCaptor = ArgumentCaptor.forClass(Model.class);
        verify(repositoryGestion).loadSimpleObjectWithoutDeletion(any(), modelCaptor.capture(), any());
        return modelCaptor.getValue();
    }

    private String validationStateOfCapturedModel() throws RmesException {
        for (Statement st : capturedModel()) {
            if (st.getPredicate().equals(INSEE.VALIDATION_STATE)) {
                return st.getObject().stringValue();
            }
        }
        return null;
    }
}
