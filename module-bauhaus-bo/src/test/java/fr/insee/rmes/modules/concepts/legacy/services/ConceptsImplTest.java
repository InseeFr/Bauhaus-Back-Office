package fr.insee.rmes.modules.concepts.legacy.services;

import static fr.insee.rmes.modules.commons.legacy.services.SortedLabelRows.assertSortedByLabelWithMergedAltLabels;
import static fr.insee.rmes.modules.commons.legacy.services.SortedLabelRows.rowsWithDuplicatesAndDiacritics;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import fr.insee.rmes.config.BauhausIriFactoryStub;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.RmesBadRequestException;
import fr.insee.rmes.exceptions.RmesNotFoundException;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.concepts.collections.domain.port.serverside.CollectionRepository;
import fr.insee.rmes.modules.concepts.concept.domain.model.ConceptForAdvancedSearch;
import fr.insee.rmes.modules.concepts.legacy.model.CollectionForExport;
import fr.insee.rmes.modules.concepts.legacy.model.PartialConcept;
import fr.insee.rmes.modules.concepts.legacy.queries.ConceptCollectionsQueries;
import fr.insee.rmes.modules.concepts.legacy.queries.ConceptConceptsQueries;
import fr.insee.rmes.modules.concepts.legacy.services.collections.CollectionExportBuilder;
import fr.insee.rmes.modules.concepts.legacy.services.concepts.ConceptsExportBuilder;
import fr.insee.rmes.modules.concepts.legacy.services.concepts.LegacyConceptsRepository;
import fr.insee.rmes.modules.organisations.domain.model.OrganisationOption;
import fr.insee.rmes.modules.organisations.domain.port.clientside.OrganisationService;
import fr.insee.rmes.modules.shared_kernel.domain.model.Language;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.ExportResponseBuilder;
import fr.insee.rmes.utils.FilesUtils;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.xmlunit.builder.DiffBuilder;
import org.xmlunit.diff.Diff;

@ExtendWith(MockitoExtension.class)
class ConceptsImplTest {

    private static final BauhausIriFactory IRI_FACTORY = BauhausIriFactoryStub.stub("concepts");

    @Mock
    LegacyConceptsRepository legacyConceptsRepository;

    @Mock
    RepositoryGestion repoGestion;

    @Mock
    CollectionExportBuilder collectionExport;

    @Mock
    CollectionForExport collectionForExport;

    @Mock
    CollectionRepository collectionRepository;

    @Mock
    OrganisationService organisationService;

    @Mock
    ConceptConceptsQueries conceptConceptsQueries;

    @Mock
    ConceptCollectionsQueries conceptCollectionsQueries;

    @Test
    void shouldReturnFileNameForExport() {
        when(collectionForExport.getId()).thenReturn("421");
        when(collectionForExport.getPrefLabelLg1()).thenReturn("FR");
        String response = FilesUtils.generateFinalFileNameWithoutExtension(
                collectionForExport.getId() + "-" + collectionForExport.getPrefLabelLg1(), 32);
        assertEquals("421Fr", response);
    }

    @Test
    void shouldGetConceptsList() throws RmesException {
        ConceptsImpl conceptsImpl = listingConceptsImpl();
        when(repoGestion.getResponseAsArray(any())).thenReturn(rowsWithDuplicatesAndDiacritics());
        var concepts = conceptsImpl.getConcepts().stream().toList();

        assertSortedByLabelWithMergedAltLabels(
                concepts, PartialConcept::id, PartialConcept::label, PartialConcept::altLabel);
    }

    @Test
    void shouldGetConceptsListForAdvancedSearch() throws RmesException {
        ConceptsImpl conceptsImpl = listingConceptsImpl();
        when(repoGestion.getResponseAsArray(any())).thenReturn(rowsWithDuplicatesAndDiacritics());
        var concepts = conceptsImpl.getConceptsSearch().stream().toList();

        assertSortedByLabelWithMergedAltLabels(
                concepts,
                ConceptForAdvancedSearch::id,
                ConceptForAdvancedSearch::label,
                ConceptForAdvancedSearch::altLabel);
    }

    @Test
    void shouldReturnFileName() {
        CollectionForExport collection = new CollectionForExport();
        collection.setId("1");
        collection.setPrefLabelLg1("Lg1Collection");
        collection.setPrefLabelLg2("Lg2Collection");

        ConceptsImpl conceptsImpl =
                new ConceptsImpl(null, null, null, null, null, null, null, null, 10, null, null, IRI_FACTORY);

        assertEquals("1Lg1collec", conceptsImpl.getFileNameForExport(collection, Language.lg1));
        assertEquals("1Lg2collec", conceptsImpl.getFileNameForExport(collection, Language.lg2));
    }

    /** Un échec de lecture remonte aux gestionnaires d'erreur au lieu d'un corps texte (ADR-1264). */
    @Test
    void shouldLetAFailedExportReadReachTheErrorHandlers() throws RmesException {
        ConceptsExportBuilder conceptsExport = mock(ConceptsExportBuilder.class);
        when(conceptsExport.getConceptData("c1000")).thenThrow(new RmesNotFoundException("Concept not found", "c1000"));
        ConceptsImpl conceptsImpl = new ConceptsImpl(
                null,
                null,
                null,
                null,
                null,
                conceptsExport,
                null,
                null,
                10,
                null,
                conceptConceptsQueries,
                IRI_FACTORY);

        assertThrows(
                RmesNotFoundException.class,
                () -> conceptsImpl.exportConcept("c1000", MediaType.APPLICATION_OCTET_STREAM_VALUE));
    }

    @Test
    void exportConceptTest() throws RmesException, IOException, URISyntaxException {
        // GIVEN
        var idConcept = "c1116";
        ConceptsExportBuilder conceptsExportBuilder = new ConceptsExportBuilder(
                repoGestion,
                null,
                null,
                null,
                legacyConceptsRepository,
                organisationService,
                new ExportResponseBuilder(200, null),
                conceptConceptsQueries);

        ConceptsImpl conceptsImpl = new ConceptsImpl(
                null,
                null,
                null,
                null,
                null,
                conceptsExportBuilder,
                null,
                null,
                10,
                null,
                conceptConceptsQueries,
                IRI_FACTORY);

        JSONObject jsonConcept = new JSONObject("""
                {
                    "valid": "2023-10-18T00:00:00",
                    "creator": "SSM-SDES",
                    "contributor": "DG75-L201",
                    "validationState": "Unpublished",
                    "prefLabelLg1": "Accidents corporels de la circulation",
                    "prefLabelLg2": "Road accidents",
                    "created": "2002-12-23T00:00:00",
                    "modified": "2023-10-19T08:52:59.170187",
                    "id": "c1116",
                    "disseminationStatus": "http://id.insee.fr/codes/base/statutDiffusion/PublicGenerique",
                    "conceptVersion": "2"
                }
                """);
        when(legacyConceptsRepository.getConceptById(idConcept)).thenReturn(jsonConcept);
        when(organisationService.getOrganisationsMap(List.of("SSM-SDES", "DG75-L201")))
                .thenReturn(Map.of(
                        "SSM-SDES",
                                new OrganisationOption("SSM-SDES", "Service des données et études statistiques (SDES)"),
                        "DG75-L201",
                                new OrganisationOption(
                                        "DG75-L201", "Division Concepts, harmonisation et nomenclatures")));
        when(repoGestion.getResponseAsArray(any())).thenReturn(new JSONArray());
        when(repoGestion.getResponseAsObject(any())).thenReturn(new JSONObject("""
                {
                    "definitionLg2": "<div xmlns=\\"http://www.w3.org/1999/xhtml\\"><p>A traffic accident is defined as an accident involving at least one vehicle on a road open to public traffic in which at least one person is injured or killed.<\\/p><\\/div>",
                    "definitionLg1": "<div xmlns=\\"http://www.w3.org/1999/xhtml\\"><p>Est défini comme accident corporel de la circulation tout accident impliquant au moins un véhicule, survenant sur une voie ouverte à la circulation publique, et dans lequel au moins une personne est blessée ou tuée.<\\/p><ul><li>aucun diplôme :<ul><li>pas de scolarité<\\/li><li>scolarité jusqu'à la fin du collège<\\/li><\\/ul><\\/li><li>CAP, BEP<\\/li><\\/ul><\\/div>",
                    "editorialNoteLg1": "<div xmlns=\\"http://www.w3.org/1999/xhtml\\"><p>Les accidents corporels de la circulation sont définis par l'arrêté du 27 mars 2007 relatif aux conditions d'élaboration des statistiques relatives aux accidents corporels de la circulation.<\\/p><\\/div>",
                    "changeNoteLg1": "<div xmlns=\\"http://www.w3.org/1999/xhtml\\"><p>Ajout définition courte<\\/p><\\/div>",
                    "editorialNoteLg2": "<div xmlns=\\"http://www.w3.org/1999/xhtml\\"><p>Accidents involving bodily injury are defined by the order of 27 March 2007 relating to the conditions for compiling statistics on accidents involving bodily injury.<\\/p><\\/div>",
                    "scopeNoteLg2": "<div xmlns=\\"http://www.w3.org/1999/xhtml\\"><p>A traffic accident is defined as an accident involving at least one vehicle on a road open to public traffic in which at least one person is injured or killed.<\\/p><\\/div>",
                    "scopeNoteLg1": "<div xmlns=\\"http://www.w3.org/1999/xhtml\\"><p>Est défini comme accident corporel de la circulation tout accident impliquant au moins un véhicule, survenant sur une voie ouverte à la circulation publique, et dans lequel au moins une personne est blessée ou tuée.<\\/p><\\/div>"
                }
                """));

        String expectedXmlForOdtContent = Files.readAllLines(Path.of(ConceptsImplTest.class
                        .getResource("/expectedTestsResult/accidentsCorporelsDeLaCirculation-c1116_content.xml")
                        .toURI()))
                .stream()
                .reduce((a, b) -> a + "\n" + b)
                .get();

        // WHEN
        ResponseEntity<ByteArrayResource> result = (ResponseEntity<ByteArrayResource>)
                conceptsImpl.exportConcept(idConcept, MediaType.APPLICATION_OCTET_STREAM_VALUE);
        // THEN
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(result.getHeaders().getContentDisposition().getFilename()).isEqualTo("c1116accid.odt");

        Diff inputsDiffs = DiffBuilder.compare(expectedXmlForOdtContent)
                .withTest(getOdtContent(result.getBody().getByteArray()))
                .ignoreWhitespace()
                .ignoreComments()
                .build();
        assertFalse(inputsDiffs.hasDifferences(), inputsDiffs.fullDescription());
    }

    private String getOdtContent(byte[] byteArray) {
        try (InputStream inputStream = new ByteArrayInputStream(byteArray);
                ZipInputStream zipInputStream = new ZipInputStream(inputStream)) {
            setoffStreamToEntryContentXML(zipInputStream);
            return new String(zipInputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static ZipEntry setoffStreamToEntryContentXML(ZipInputStream zipInputStream) throws IOException {
        ZipEntry zipEntry;
        while ((zipEntry = zipInputStream.getNextEntry()) != null) {
            if ("content.xml".equals(zipEntry.getName())) {
                return zipEntry;
            }
        }
        return null;
    }

    @Test
    void shouldListTheConceptsWaitingForValidation() throws RmesException {
        when(conceptConceptsQueries.conceptsToValidateQuery()).thenReturn("to-validate-query");
        when(repoGestion.getResponseAsArray("to-validate-query"))
                .thenReturn(new JSONArray().put(new JSONObject().put("id", "c1000")));

        assertThat(conceptsImpl().getConceptsToValidate()).contains("c1000");
    }

    @Test
    void shouldListTheCollectionsWaitingForValidation() throws RmesException {
        when(conceptCollectionsQueries.collectionsToValidateQuery()).thenReturn("to-validate-query");
        when(repoGestion.getResponseAsArray("to-validate-query"))
                .thenReturn(new JSONArray().put(new JSONObject().put("id", "col1000")));

        assertThat(conceptsImpl().getCollectionsToValidate()).contains("col1000");
    }

    @Test
    void shouldReadTheNotesOfAGivenVersionOfTheConcept() throws RmesException {
        when(conceptConceptsQueries.conceptNotesQuery("c1000", 2)).thenReturn("notes-query");
        when(repoGestion.getResponseAsObject("notes-query"))
                .thenReturn(new JSONObject().put("definitionLg1", "définition"));

        assertThat(conceptsImpl().getConceptNotesByID("c1000", 2)).contains("définition");
    }

    /** Un concept qui vit dans plusieurs graphes ne peut pas être supprimé depuis l'un d'eux. */
    @Test
    void shouldRejectTheDeletionOfAConceptUsedInSeveralGraphs() throws RmesException {
        givenAConceptUsedInGraphs(new JSONArray().put("http://graphe/1").put("http://graphe/2"));

        RmesException exception =
                assertThrows(RmesBadRequestException.class, () -> conceptsImpl().deleteConcept("c1000"));

        assertThat(exception.getDetails()).contains("cannot be deleted because it is used in several graphs");
        assertThat(new JSONObject(exception.getDetails()).toMap())
                .containsOnlyKeys("code", "message", "idConcept")
                .containsEntry("idConcept", "c1000");
    }

    @Test
    void shouldRejectTheDeletionOfAConceptLinkedToAnotherOne() throws RmesException {
        givenAConceptUsedInGraphs(new JSONArray().put("http://graphe/1"));
        when(legacyConceptsRepository.getRelatedConcepts(anyString()))
                .thenReturn(new JSONArray().put(new JSONObject().put("id", "c1001")));

        RmesException exception =
                assertThrows(RmesBadRequestException.class, () -> conceptsImpl().deleteConcept("c1000"));

        assertThat(exception.getDetails()).contains("cannot be deleted because it is linked to other concepts");
        assertThat(new JSONObject(exception.getDetails()).toMap())
                .containsOnlyKeys("code", "message", "idConcept")
                .containsEntry("idConcept", "c1000");
    }

    @Test
    void shouldReportADeletionThatTheRepositoryDidNotAccept() throws RmesException {
        givenAConceptUsedInGraphs(new JSONArray().put("http://graphe/1"));
        when(legacyConceptsRepository.getRelatedConcepts(anyString())).thenReturn(new JSONArray());
        when(legacyConceptsRepository.deleteConcept("c1000")).thenReturn(HttpStatus.CONFLICT);

        RmesException exception =
                assertThrows(RmesException.class, () -> conceptsImpl().deleteConcept("c1000"));

        assertThat(exception.getStatus()).isEqualTo(500);
    }

    @Test
    void shouldDeleteAConceptThatIsNeitherSharedNorLinked() throws RmesException {
        givenAConceptUsedInGraphs(new JSONArray().put("http://graphe/1"));
        when(legacyConceptsRepository.getRelatedConcepts(anyString())).thenReturn(new JSONArray());
        when(legacyConceptsRepository.deleteConcept("c1000")).thenReturn(HttpStatus.OK);

        conceptsImpl().deleteConcept("c1000");

        verify(legacyConceptsRepository).deleteConcept("c1000");
    }

    private ConceptsImpl conceptsImpl() {
        return new ConceptsImpl(
                repoGestion,
                null,
                null,
                null,
                legacyConceptsRepository,
                null,
                collectionExport,
                null,
                10,
                conceptCollectionsQueries,
                conceptConceptsQueries,
                IRI_FACTORY);
    }

    private ConceptsImpl listingConceptsImpl() {
        return new ConceptsImpl(
                repoGestion,
                null,
                null,
                null,
                null,
                null,
                collectionExport,
                null,
                10,
                null,
                conceptConceptsQueries,
                IRI_FACTORY);
    }

    private void givenAConceptUsedInGraphs(JSONArray graphs) throws RmesException {
        when(legacyConceptsRepository.getGraphsWithConcept(anyString())).thenReturn(graphs);
    }
}
