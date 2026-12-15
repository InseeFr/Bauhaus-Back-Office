package fr.insee.rmes.modules.operations.legacy.services.series;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import fr.insee.rmes.Constants;
import fr.insee.rmes.config.BauhausIriFactoryStub;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.RmesBadRequestException;
import fr.insee.rmes.exceptions.RmesNotFoundException;
import fr.insee.rmes.json.JSONUtils;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.operations.legacy.queries.OperationSeriesQueries;
import fr.insee.rmes.modules.operations.legacy.services.OperationsParentRepository;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import java.util.List;
import java.util.stream.Stream;
import org.eclipse.rdf4j.common.iteration.CloseableIteratorIteration;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.vocabulary.DC;
import org.eclipse.rdf4j.model.vocabulary.DCTERMS;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.repository.RepositoryResult;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SeriesPublicationTest {

    @Mock
    OperationsParentRepository operationsParentRepository;

    @Mock
    ResourcePublisher resourcePublisher;

    @Mock
    RepositoryGestion repoGestion;

    @Mock
    RepositoryPublication repositoryPublication;

    @Mock
    OperationSeriesQueries operationSeriesQueries;

    @Mock
    RepositoryConnection repositoryConnection;

    @Mock
    RepositoryResult<Statement> statements;

    @Mock
    RepositoryResult<Statement> hasPartStatements;

    @Mock
    RepositoryResult<Statement> replacesStatements;

    @Mock
    RepositoryResult<Statement> isReplacedByStatements;

    @Mock
    Statement statement;

    @Mock
    Resource resource;

    @Mock
    IRI iri;

    private static final String SERIES_ID = "series123";
    private static final IRI GRAPH =
            SimpleValueFactory.getInstance().createIRI("http://rdf.insee.fr/graphes/operations");
    private static final String FAMILY_ID = "family123";
    private static final BauhausIriFactory IRI_FACTORY = BauhausIriFactoryStub.stub("operations/serie");
    /** L'IRI de gestion de la série, telle que la vraie fabrique la construit. */
    private static final IRI SERIES_IRI = IRI_FACTORY.series(SERIES_ID);

    private SeriesPublication seriesPublication;
    private JSONObject seriesJson;

    @BeforeEach
    void setUp() {
        seriesPublication = new SeriesPublication(
                operationsParentRepository,
                resourcePublisher,
                repoGestion,
                repositoryPublication,
                operationSeriesQueries,
                IRI_FACTORY);

        JSONObject familyJson = new JSONObject();
        familyJson.put(Constants.ID, "family123");

        seriesJson = new JSONObject();
        seriesJson.put(Constants.FAMILY, familyJson);
    }

    @Test
    void publishSeries_shouldThrowRmesBadRequestException_whenSeriesIsAlreadyPublished() throws RmesException {
        String seriesId = "series123";

        when(operationsParentRepository.getFamOpSerValidationStatus(seriesId))
                .thenReturn(ValidationStatus.VALIDATED.getValue());

        RmesBadRequestException exception = assertThrows(
                RmesBadRequestException.class, () -> seriesPublication.publishSeries(seriesId, seriesJson, GRAPH));

        assertThat(exception.getDetails()).contains("\"code\":1301");
        assertThat(exception.getDetails()).contains("Series: " + seriesId);
        verify(repoGestion, never()).getConnection();
    }

    @Test
    void publishSeries_shouldNotThrow_whenSeriesHasBeenModifiedSinceItsPublication() throws RmesException {
        String seriesId = "series123";

        when(operationsParentRepository.getFamOpSerValidationStatus(seriesId))
                .thenReturn(ValidationStatus.MODIFIED.getValue());
        when(operationsParentRepository.getValidationStatus("family123"))
                .thenReturn(ValidationStatus.UNPUBLISHED.getValue());

        RmesBadRequestException exception = assertThrows(
                RmesBadRequestException.class, () -> seriesPublication.publishSeries(seriesId, seriesJson, GRAPH));

        assertThat(exception.getDetails()).contains("cannot be published before its family is published");
    }

    @Test
    void publishSeries_shouldThrowRmesBadRequestException_whenFamilyIsUnpublished() throws RmesException {
        assertPublicationRejectedUntilTheFamilyIsPublished(ValidationStatus.UNPUBLISHED.getValue());
    }

    @Test
    void publishSeries_shouldThrowRmesNotFoundException_whenSeriesDoesNotExist() throws RmesException {
        givenValidatedFamily();

        try (MockedStatic<ResourcePublisher> mockedResourcePublisher = mockStatic(ResourcePublisher.class)) {

            givenPublishableSeries(mockedResourcePublisher);

            when(repoGestion.getStatements(repositoryConnection, SERIES_IRI, GRAPH))
                    .thenReturn(statements);
            when(statements.hasNext()).thenReturn(false); // This will trigger the checkIfSeriesExist exception

            RmesNotFoundException exception = assertThrows(
                    RmesNotFoundException.class, () -> seriesPublication.publishSeries(SERIES_ID, seriesJson, GRAPH));

            assertThat(exception.getDetails()).contains(SERIES_ID);
        }
    }

    @Test
    void publishSeries_shouldSuccessfullyPublish_whenConditionsAreMet() throws RmesException {
        JSONArray operations = new JSONArray();
        JSONObject operation = new JSONObject();
        operation.put("operation", "http://example.org/operation1");
        operations.put(operation);

        publishExistingSeries(operations);

        verify(repositoryPublication).publishResource(eq(resource), any(Model.class), eq("serie"), eq(GRAPH));
        verify(statements).close();
        verify(hasPartStatements).close();
        verify(replacesStatements).close();
        verify(isReplacedByStatements).close();
        verify(repositoryConnection).close();
    }

    @Test
    void addStatementsToModel_shouldAddAllStatements() {
        Model model = new LinkedHashModel();

        when(hasPartStatements.hasNext()).thenReturn(true, true, false);
        when(hasPartStatements.next()).thenReturn(statement, statement);
        givenStatementLinkingResources();

        seriesPublication.addStatementsToModel(model, hasPartStatements, GRAPH);

        assertThat(model).hasSize(1);
    }

    @Test
    void transformSubjectAndObject_shouldTransformBothSubjectAndObject() {
        Model model = new LinkedHashModel();

        givenStatementLinkingResources();

        seriesPublication.transformSubjectAndObject(model, statement, GRAPH);

        verify(resourcePublisher, times(2)).tranformBaseURIToPublish(resource);
        assertThat(model).hasSize(1);
    }

    @Test
    void constructor_shouldCreateInstanceWithAllDependencies() {
        SeriesPublication publication = new SeriesPublication(
                operationsParentRepository,
                resourcePublisher,
                repoGestion,
                repositoryPublication,
                operationSeriesQueries,
                IRI_FACTORY);

        assertThat(publication).isNotNull();
    }

    @Test
    void publishSeries_shouldHandleNullFamily() {
        String seriesId = "series123";
        JSONObject emptySeries = new JSONObject();

        assertThrows(Exception.class, () -> seriesPublication.publishSeries(seriesId, emptySeries, GRAPH));
    }

    @Test
    void publishSeries_shouldValidateStatusCorrectly() throws RmesException {
        assertPublicationRejectedUntilTheFamilyIsPublished(Constants.UNDEFINED);
    }

    @Test
    void publishSeries_shouldHandleModifiedStatus() throws RmesException {
        assertPublicationRejectedUntilTheFamilyIsPublished(ValidationStatus.MODIFIED.getValue());
    }

    @Test
    void publishSeries_shouldHandlePredicatesCorrectly() throws RmesException {
        publishExistingSeries(new JSONArray());

        verify(resourcePublisher, times(1)).tranformBaseURIToPublish(any(Resource.class));
    }

    /**
     * #1663 : le propriétaire (dc:creator) est stocké en gestion comme IRI d'organisation ; il doit
     * être réécrit vers la base de publication, sinon une IRI http://bauhaus/… fuit en diffusion.
     */
    @Test
    void publishSeries_shouldRewriteTheCreatorOrganisationToThePublicationBase() throws RmesException {
        SimpleValueFactory vf = SimpleValueFactory.getInstance();
        ResourcePublisher realResourcePublisher =
                new ResourcePublisher("http://bauhaus/", "http://id.insee.fr/", null, null);
        SeriesPublication publication = new SeriesPublication(
                operationsParentRepository,
                realResourcePublisher,
                repoGestion,
                repositoryPublication,
                operationSeriesQueries,
                IRI_FACTORY);
        IRI seriesIri = SERIES_IRI;
        Statement creator = vf.createStatement(
                seriesIri, DC.CREATOR, vf.createIRI("http://bauhaus/organisations/insee/HIE2001113"));
        givenValidatedFamily();

        when(operationSeriesQueries.getPublishedOperationsForSeries(anyString()))
                .thenReturn("SELECT * WHERE { }");
        when(repoGestion.getResponseAsArray(anyString())).thenReturn(new JSONArray());
        when(repoGestion.getStatements(repositoryConnection, seriesIri, GRAPH))
                .thenReturn(new RepositoryResult<>(
                        new CloseableIteratorIteration<>(List.of(creator).iterator())));
        when(repoGestion.getStatementsPredicateObject(repositoryConnection, DCTERMS.HAS_PART, seriesIri, GRAPH))
                .thenReturn(hasPartStatements);
        when(repoGestion.getStatementsPredicateObject(repositoryConnection, DCTERMS.REPLACES, seriesIri, GRAPH))
                .thenReturn(replacesStatements);
        when(repoGestion.getStatementsPredicateObject(repositoryConnection, DCTERMS.IS_REPLACED_BY, seriesIri, GRAPH))
                .thenReturn(isReplacedByStatements);

        publication.publishSeries(SERIES_ID, seriesJson, GRAPH);

        ArgumentCaptor<Model> model = ArgumentCaptor.forClass(Model.class);
        verify(repositoryPublication).publishResource(any(Resource.class), model.capture(), eq("serie"), eq(GRAPH));
        assertThat(model.getValue().filter(null, DC.CREATOR, null).objects())
                .containsExactly(vf.createIRI("http://id.insee.fr/organisations/insee/HIE2001113"));
    }

    /**
     * La famille porte un statut que {@link PublicationUtils#isUnublished} juge non publié : la
     * série est refusée, et le message nomme la série et sa famille.
     */
    private void assertPublicationRejectedUntilTheFamilyIsPublished(String familyStatus) throws RmesException {
        when(operationsParentRepository.getValidationStatus(FAMILY_ID)).thenReturn(familyStatus);

        try (MockedStatic<ResourcePublisher> mockedResourcePublisher = mockStatic(ResourcePublisher.class)) {
            mockedResourcePublisher
                    .when(() -> ResourcePublisher.isUnublished(familyStatus))
                    .thenReturn(true);

            RmesBadRequestException exception = assertThrows(
                    RmesBadRequestException.class, () -> seriesPublication.publishSeries(SERIES_ID, seriesJson, GRAPH));

            assertThat(exception.getDetails()).contains("Series: " + SERIES_ID + " ; Family: " + FAMILY_ID);
        }
    }

    /**
     * Publie une série existante d'une famille validée, dont les opérations publiées sont
     * {@code operations}.
     */
    private void publishExistingSeries(JSONArray operations) throws RmesException {
        givenValidatedFamily();

        try (MockedStatic<ResourcePublisher> mockedResourcePublisher = mockStatic(ResourcePublisher.class);
                MockedStatic<JSONUtils> mockedJSONUtils = mockStatic(JSONUtils.class)) {

            givenPublishableSeries(mockedResourcePublisher);
            givenStatementsOfAnExistingSeries(mockedJSONUtils, operations);

            seriesPublication.publishSeries(SERIES_ID, seriesJson, GRAPH);
        }
    }

    private void givenValidatedFamily() throws RmesException {
        when(operationsParentRepository.getValidationStatus(FAMILY_ID))
                .thenReturn(ValidationStatus.VALIDATED.getValue());
        when(repoGestion.getConnection()).thenReturn(repositoryConnection);
    }

    private void givenPublishableSeries(MockedStatic<ResourcePublisher> mockedResourcePublisher) {
        mockedResourcePublisher
                .when(() -> ResourcePublisher.isUnublished(ValidationStatus.VALIDATED.getValue()))
                .thenReturn(false);
    }

    /** La série existe (un triplet), et ses liens hasPart / replaces / isReplacedBy sont lus. */
    private void givenStatementsOfAnExistingSeries(MockedStatic<JSONUtils> mockedJSONUtils, JSONArray operations)
            throws RmesException {
        when(operationSeriesQueries.getPublishedOperationsForSeries(anyString()))
                .thenReturn("SELECT * WHERE { }");

        mockedJSONUtils.when(() -> JSONUtils.stream(any(JSONArray.class))).thenReturn(Stream.empty());

        when(repoGestion.getStatements(repositoryConnection, SERIES_IRI, GRAPH)).thenReturn(statements);
        when(repoGestion.getStatementsPredicateObject(repositoryConnection, DCTERMS.HAS_PART, SERIES_IRI, GRAPH))
                .thenReturn(hasPartStatements);
        when(repoGestion.getStatementsPredicateObject(repositoryConnection, DCTERMS.REPLACES, SERIES_IRI, GRAPH))
                .thenReturn(replacesStatements);
        when(repoGestion.getStatementsPredicateObject(repositoryConnection, DCTERMS.IS_REPLACED_BY, SERIES_IRI, GRAPH))
                .thenReturn(isReplacedByStatements);
        when(repoGestion.getResponseAsArray(anyString())).thenReturn(operations);

        when(statements.hasNext()).thenReturn(true, false);

        when(resourcePublisher.tranformBaseURIToPublish(any(Resource.class))).thenReturn(resource);
    }

    private void givenStatementLinkingResources() {
        when(statement.getSubject()).thenReturn(resource);
        when(statement.getPredicate()).thenReturn(iri);
        when(statement.getObject()).thenReturn(resource);
        when(resourcePublisher.tranformBaseURIToPublish(any(Resource.class))).thenReturn(resource);
    }
}
