package fr.insee.rmes.bauhaus_services.classifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import fr.insee.rmes.bauhaus_services.rdf_utils.RdfTriples;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.graphdb.ontologies.EVOC;
import fr.insee.rmes.graphdb.ontologies.INSEE;
import fr.insee.rmes.graphdb.ontologies.XKOS;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Literal;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.base.InternedIRI;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.XSD;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ClassificationNoteServiceImplTest {
    @Mock
    private RepositoryGestion repositoryGestion;

    @InjectMocks
    private ClassificationNoteServiceImpl service;

    @Test
    void testAddNotes_shouldDeleteAndAddTriplets_whenValueIsPresent() throws RmesException {
        // Given
        String iri = "http://example.org/note";
        String value = "This is **markdown** content.";
        Model model = new LinkedHashModel();
        Resource graph = graph();
        // When
        service.addNotes(graph, iri, value, model);

        // Then
        verifyPreviousNoteTripletsDeleted(RdfTriples.iriAsIs(iri), graph);

        assertEquals(
                "[(http://example.org/note, http://eurovoc.europa.eu/schema#noteLiteral, \"<div xmlns=\"http://www.w3.org/1999/xhtml\"><p>This is <strong>markdown</strong> content.</p></div>\") [namespaceGraphlocalNameGraph], (http://example.org/note, http://rdf-vocabulary.ddialliance.org/xkos#plainText, \"This is markdown content.\") [namespaceGraphlocalNameGraph], (http://example.org/note, http://www.w3.org/1999/02/22-rdf-syntax-ns#value, \"This is **markdown** content.\") [namespaceGraphlocalNameGraph]]",
                model.toString());
    }

    @Test
    void testAddNotes_shouldOnlyDelete_whenValueIsEmpty() throws RmesException {
        String iri = "http://example.org/note";
        String value = ""; // empty
        Model model = new LinkedHashModel();
        Resource graph = graph();

        service.addNotes(graph, iri, value, model);

        verifyPreviousNoteTripletsDeleted(RdfTriples.iriAsIs(iri), graph);

        assertEquals("[]", model.toString());
    }

    @Test
    void testAddNotes_shouldDoNothing_whenIriIsEmpty() throws RmesException {
        String value = "some value";
        Model model = new LinkedHashModel();
        Resource graph = graph();

        service.addNotes(graph, null, value, model);

        verifyNoInteractions(repositoryGestion);
        assertEquals("[]", model.toString());
    }

    @Test
    void addValidity_shouldReplaceTheValidityDatesOfTheNote() throws RmesException {
        IRI noteIri = RdfTriples.iriAsIs("http://example.org/note");
        Model model = new LinkedHashModel();
        Resource graph = graph();

        service.addValidity(graph, "http://example.org/note", "2020-01-01T00:00:00.000Z", "2024-12-31", model);

        verify(repositoryGestion).deleteTripletByPredicate(noteIri, INSEE.VALIDFROM, graph, null);
        verify(repositoryGestion).deleteTripletByPredicate(noteIri, INSEE.VALIDUNTIL, graph, null);
        assertThat(model.filter(noteIri, INSEE.VALIDFROM, null, graph).objects())
                .singleElement()
                .satisfies(date -> {
                    assertThat(date.stringValue()).isEqualTo("2020-01-01T00:00:00");
                    assertThat(((Literal) date).getDatatype()).isEqualTo(XSD.DATETIME);
                });
        assertThat(model.filter(noteIri, INSEE.VALIDUNTIL, null, graph).objects())
                .singleElement()
                .satisfies(date -> assertThat(date.stringValue()).isEqualTo("2024-12-31T00:00:00"));
    }

    @Test
    void addValidity_shouldOnlyDelete_whenTheDatesAreEmpty() throws RmesException {
        IRI noteIri = RdfTriples.iriAsIs("http://example.org/note");
        Model model = new LinkedHashModel();
        Resource graph = graph();

        service.addValidity(graph, "http://example.org/note", "", null, model);

        verify(repositoryGestion).deleteTripletByPredicate(noteIri, INSEE.VALIDFROM, graph, null);
        verify(repositoryGestion).deleteTripletByPredicate(noteIri, INSEE.VALIDUNTIL, graph, null);
        assertThat(model).isEmpty();
    }

    @Test
    void addValidity_shouldDoNothing_whenIriIsEmpty() throws RmesException {
        Model model = new LinkedHashModel();

        service.addValidity(graph(), null, "2020-01-01", "2024-12-31", model);

        verifyNoInteractions(repositoryGestion);
        assertThat(model).isEmpty();
    }

    private static Resource graph() {
        return new InternedIRI("namespaceGraph", "localNameGraph");
    }

    private void verifyPreviousNoteTripletsDeleted(IRI noteIri, Resource graph) throws RmesException {
        verify(repositoryGestion).deleteTripletByPredicate(noteIri, EVOC.NOTE_LITERAL, graph, null);
        verify(repositoryGestion).deleteTripletByPredicate(noteIri, XKOS.PLAIN_TEXT, graph, null);
        verify(repositoryGestion).deleteTripletByPredicate(noteIri, RDF.VALUE, graph, null);
    }
}
