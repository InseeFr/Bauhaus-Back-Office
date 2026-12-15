package fr.insee.rmes.testcontainers.documentations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import fr.insee.rmes.config.DocumentationsPropertiesStub;
import fr.insee.rmes.config.GraphsPropertiesStub;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.ErrorCodes;
import fr.insee.rmes.exceptions.RmesMissingDocumentsException;
import fr.insee.rmes.graphdb.RepositoryInitiator;
import fr.insee.rmes.graphdb.RepositoryUtils;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausUriBuilder;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.operations.legacy.services.documentations.DocumentationPublication;
import fr.insee.rmes.modules.operations.legacy.services.documentations.documents.DocumentsPublication;
import fr.insee.rmes.modules.operations.msd.DocumentationConfiguration;
import fr.insee.rmes.modules.organisations.OrganisationsProperties;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.testcontainers.WithGraphDBContainer;
import fr.insee.rmes.utils.XhtmlToMarkdownUtils;
import java.lang.reflect.Field;
import java.util.Optional;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

@Tag("integration")
class DocumentationPublicationTest extends WithGraphDBContainer {

    RepositoryGestion repositoryGestion = new RepositoryGestion(
            getRdfGestionConnectionDetails(), new RepositoryUtils(null, RepositoryInitiator.Type.DISABLED));

    private RepositoryPublication repositoryPublication;
    private DocumentationPublication documentationPublication;
    private DocumentsPublication documentsPublication;

    @BeforeAll
    static void initData() {
        container.withTrigFiles("documentation-publication-test.trig");
    }

    @BeforeEach
    void setUp() {

        // Create a simple PropertiesFinder for BauhausUriBuilder
        BauhausUriBuilder.PropertiesFinder propertiesFinder = Optional::of;

        BauhausUriBuilder bauhausUriBuilder =
                new BauhausUriBuilder("http://publication/", "http://bauhaus/", propertiesFinder);

        RepositoryUtils repositoryUtils = new RepositoryUtils(null, RepositoryInitiator.Type.DISABLED);

        // For publication repository, we use the same GraphDB instance
        repositoryPublication = new RepositoryPublication(
                getRdfGestionConnectionDetails().getUrlServer(),
                getRdfGestionConnectionDetails().repositoryId(),
                repositoryUtils);

        ResourcePublisher resourcePublisher = new ResourcePublisher(
                "http://bauhaus/", "http://publication/", repositoryGestion, repositoryPublication);

        // Create DocumentsPublication mock (we don't need to test document publication here)
        documentsPublication = Mockito.mock(DocumentsPublication.class);

        // Create DocumentationPublication with constructor injection
        var documentationConfiguration = new DocumentationConfiguration(
                new DocumentationConfiguration.Geographie("territoire"), "Rapport qualité :", "Quality report:");
        documentationPublication = new DocumentationPublication(
                repositoryGestion,
                repositoryPublication,
                resourcePublisher,
                documentsPublication,
                documentationConfiguration,
                new OrganisationsProperties("organisations"),
                new BauhausIriFactory(
                        GraphsPropertiesStub.stub(), bauhausUriBuilder, DocumentationsPropertiesStub.stub()));
    }

    private void injectField(Object target, String fieldName, Object value) throws Exception {
        Class<?> clazz = target.getClass();
        while (clazz != null) {
            try {
                Field field = clazz.getDeclaredField(fieldName);
                field.setAccessible(true);
                field.set(target, value);
                return;
            } catch (NoSuchFieldException _) {
                clazz = clazz.getSuperclass();
            }
        }
        throw new NoSuchFieldException("Field " + fieldName + " not found in class hierarchy");
    }

    @Test
    void shouldPublishSimsSuccessfully() {
        // SIMS 9999 exists in our test data
        assertDoesNotThrow(() -> documentationPublication.publishSims("9999"));
    }

    @Test
    void shouldBlockPublicationAndListMissingDocumentsWhenADocumentIsMissing() throws RmesException {
        Mockito.when(documentsPublication.findMissingDocuments("9999")).thenReturn(java.util.Set.of("1", "3"));

        RmesMissingDocumentsException exception =
                assertThrows(RmesMissingDocumentsException.class, () -> documentationPublication.publishSims("9999"));

        // 400 with a structured body carrying the dedicated code and the missing ids
        assertThat(exception.getStatus()).isEqualTo(org.apache.http.HttpStatus.SC_BAD_REQUEST);
        assertThat(exception.getDetails())
                .contains(String.valueOf(ErrorCodes.SIMS_PUBLICATION_MISSING_DOCUMENTS))
                .contains("1")
                .contains("3");

        // Atomicity : nothing must be published when a document is missing
        Mockito.verify(documentsPublication, Mockito.never())
                .publishAllDocumentsInSims(Mockito.anyString(), Mockito.any());
    }

    /**
     * Le contenu Markdown d'une rubrique ne fait jamais échouer flexmark : l'échec est provoqué
     * pour vérifier qu'il bloque la publication au lieu de publier la rubrique sans version HTML.
     */
    @Test
    void shouldBlockPublicationWhenARichTextRubricCannotBeConvertedToHtml() throws RmesException {
        IllegalStateException conversionFailure = new IllegalStateException("conversion failed");
        try (MockedStatic<XhtmlToMarkdownUtils> converter = Mockito.mockStatic(XhtmlToMarkdownUtils.class)) {
            converter
                    .when(() -> XhtmlToMarkdownUtils.markdownToXhtml(Mockito.anyString()))
                    .thenThrow(conversionFailure);

            assertThatThrownBy(() -> documentationPublication.publishSims("9999"))
                    .isSameAs(conversionFailure);
        }

        Mockito.verify(documentsPublication, Mockito.never())
                .publishAllDocumentsInSims(Mockito.anyString(), Mockito.any());
    }

    @Test
    void shouldThrowExceptionWhenSimsNotFound() {
        // SIMS 0000 does not exist
        RmesException exception = assertThrows(RmesException.class, () -> documentationPublication.publishSims("0000"));

        assertThat(exception.getDetails()).contains("Sims not found");
    }

    @Test
    void shouldFilterOutRestrictedRubrics() throws RmesException {
        // When publishing SIMS 9999, rubrics S.1.3 to S.1.8 should not be published
        documentationPublication.publishSims("9999");

        // Verify restricted rubrics (S.1.3-S.1.8) are filtered out
        String query = """
            SELECT ?predicate WHERE {
                GRAPH <http://rdf.insee.fr/graphes/qualite/rapport/9999> {
                    ?s ?predicate ?o .
                    FILTER(CONTAINS(STR(?predicate), "S.1.3"))
                }
            }
            """;

        var result = repositoryPublication.getResponseAsArray(query);
        assertThat(result.length()).isZero();
    }

    @Test
    void shouldPublishAllowedRubrics() throws RmesException {
        // Publish SIMS 9999
        documentationPublication.publishSims("9999");

        // Verify that allowed rubrics (like S.1.1) are published
        String query = """
            SELECT ?value WHERE {
                GRAPH <http://rdf.insee.fr/graphes/qualite/rapport/9999> {
                    ?s <http://publication/qualite/simsv2fr/attribut/S.1.1> ?value .
                }
            }
            """;

        var result = repositoryPublication.getResponseAsArray(query);
        assertThat(result).hasSizeGreaterThan(0);
    }

    @Test
    void shouldPublishOrganizationInS37() throws RmesException {
        // Publish SIMS 9999 which contains an organization reference in S.3.7
        documentationPublication.publishSims("9999");

        // Verify that S.3.7 organization reference and its label are published
        // The label is in the general organizations graph
        String query = """
            SELECT ?organisation ?label WHERE {
                GRAPH <http://rdf.insee.fr/graphes/qualite/rapport/9999> {
                    ?s <http://publication/qualite/simsv2fr/attribut/S.3.7> ?organisation .
                }
                GRAPH <http://rdf.insee.fr/graphes/organisations> {
                    ?organisation <http://www.w3.org/2000/01/rdf-schema#label> ?label .
                }
            }
            """;

        var result = repositoryPublication.getResponseAsArray(query);

        // S.3.7 should be published with the organization reference and label
        assertThat(result).hasSizeGreaterThan(0);

        // The organization URI should be transformed to publication URI
        String organisationUri = result.getJSONObject(0).getString("organisation");
        assertThat(organisationUri).contains("publication");

        // The organization label should be published
        String label = result.getJSONObject(0).getString("label");
        assertThat(label).isEqualTo("Direction des statistiques d'entreprises");
    }

    @Test
    void shouldPublishOrganizationInBothGraphs() throws RmesException {
        // Publish SIMS 9999 which contains an organization reference in S.3.7
        documentationPublication.publishSims("9999");

        // Verify data is published in the general organizations graph
        String queryGeneralGraph = """
            SELECT ?label WHERE {
                GRAPH <http://rdf.insee.fr/graphes/organisations> {
                    <http://publication/organisations/insee/DG75-F001> <http://www.w3.org/2000/01/rdf-schema#label> ?label .
                }
            }
            """;

        var resultGeneral = repositoryPublication.getResponseAsArray(queryGeneralGraph);
        assertThat(resultGeneral).hasSizeGreaterThan(0);

        // Verify data is published in the INSEE organizations graph
        String queryInseeGraph = """
            SELECT ?identifiant WHERE {
                GRAPH <http://rdf.insee.fr/graphes/organisations/insee> {
                    <http://publication/organisations/insee/DG75-F001> <http://rdf.insee.fr/def/base#identifiant> ?identifiant .
                }
            }
            """;

        var resultInsee = repositoryPublication.getResponseAsArray(queryInseeGraph);
        assertThat(resultInsee).hasSizeGreaterThan(0);
        assertThat(resultInsee.getJSONObject(0).getString("identifiant")).isEqualTo("DG75-F001");
    }

    @Test
    void shouldConvertMarkdownToHtmlWhenPublishingRichTextRubrics() throws RmesException {
        // Publish SIMS 9999
        documentationPublication.publishSims("9999");

        // Verify that RICHTEXT rubrics have both rdf:value (markdown) and insee:html (HTML)
        String queryHtmlVersion = """
            SELECT ?html WHERE {
                GRAPH <http://rdf.insee.fr/graphes/qualite/rapport/9999> {
                    ?textResource a <http://purl.org/dc/dcmitype/Text> .
                    ?textResource <http://rdf.insee.fr/def/base#html> ?html .
                }
            }
            """;

        var resultHtml = repositoryPublication.getResponseAsArray(queryHtmlVersion);

        assertThat(resultHtml).hasSizeGreaterThan(0);
        String htmlContent = resultHtml.getJSONObject(0).getString("html");
        assertThat(htmlContent).isNotEmpty();
    }
}
