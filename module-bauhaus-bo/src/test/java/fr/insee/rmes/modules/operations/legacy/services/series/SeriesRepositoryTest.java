package fr.insee.rmes.modules.operations.legacy.services.series;

import static fr.insee.rmes.modules.operations.legacy.services.OperationsRdfModelAssertions.assertAbstractsWrittenAsPlainMarkdownLiterals;
import static fr.insee.rmes.modules.operations.legacy.services.OperationsRdfModelAssertions.assertSingleIriObject;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.*;

import fr.insee.rmes.AppSpringBootTest;
import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.RmesBadRequestException;
import fr.insee.rmes.graphdb.ObjectType;
import fr.insee.rmes.graphdb.ontologies.ADMS;
import fr.insee.rmes.json.JSONUtils;
import fr.insee.rmes.modules.commons.legacy.model.links.OperationsLink;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausUriBuilder;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.operation.domain.event.BilingualLabel;
import fr.insee.rmes.modules.operation.domain.event.SeriesSaved;
import fr.insee.rmes.modules.operations.legacy.queries.OperationSeriesQueries;
import fr.insee.rmes.modules.operations.legacy.services.OperationsParentRepository;
import fr.insee.rmes.modules.operations.legacy.services.documentations.LegacyDocumentationRepository;
import fr.insee.rmes.modules.operations.legacy.services.famopeserind_utils.OperationsObjectMapper;
import fr.insee.rmes.modules.operations.legacy.services.series.validation.SeriesValidator;
import fr.insee.rmes.modules.operations.series.domain.model.Series;
import fr.insee.rmes.modules.operations.series.domain.model.commands.SeriesCommand;
import fr.insee.rmes.modules.organisations.legacy.services.OrganisationLookup;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import fr.insee.rmes.modules.shared_kernel.infrastructure.publication.ObjectPublished;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.EncodingType;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.model.vocabulary.DC;
import org.eclipse.rdf4j.model.vocabulary.DCTERMS;
import org.eclipse.rdf4j.model.vocabulary.RDFS;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;

@AppSpringBootTest
@ExtendWith(MockitoExtension.class)
class SeriesRepositoryTest {
    @Mock
    private RepositoryGestion repositoryGestion;

    @Autowired
    private OperationsObjectMapper operationsObjectMapper;

    @Autowired
    private OperationSeriesQueries operationSeriesQueries;

    @Autowired
    private BauhausIriFactory iriFactory;

    @Test
    void shouldAddAbstractPropertyAsPlainMarkdownLiterals() {
        SeriesRepository seriesRepository = seriesRepository(null, null);

        var series = new Series();
        series.setId("1");
        series.setAbstractLg1("AbstractLg1");
        series.setAbstractLg2("setAbstractLg2");
        IRI seriesIri = SimpleValueFactory.getInstance().createIRI("http://purl.org/dc/dcmitype/" + series.getId());

        assertAbstractsWrittenAsPlainMarkdownLiterals(seriesIri, seriesRepository::addMulltiLangValues);
    }

    private static final IRI TEST_GRAPH = SimpleValueFactory.getInstance().createIRI("http://test/operations");

    @Test
    void createRdfSeries_addsAdmsIdentifierTriple() throws RmesException {
        SeriesValidator validator = mock(SeriesValidator.class);
        SeriesRepository seriesRepository = seriesRepository(validator, null);
        Series series = new Series();
        series.setId("s2000");
        series.setPrefLabelLg1("Série de test");

        seriesRepository.createRdfSeries(series, null, ValidationStatus.UNPUBLISHED);

        ArgumentCaptor<Model> captor = ArgumentCaptor.forClass(Model.class);
        verify(repositoryGestion).loadObjectWithReplaceLinks(any(), captor.capture());
        IRI seriesURI = iriFactory.objectIri(ObjectType.SERIES, "s2000");
        assertThat(captor.getValue()
                        .filter(seriesURI, ADMS.HAS_IDENTIFIER, null)
                        .objects())
                .containsExactly(SimpleValueFactory.getInstance().createLiteral("s2000"));
    }

    @Test
    void createRdfSeries_writesTheSeeAlsoLinkBackFromEachLinkedObjectInItsOwnGraph() throws RmesException {
        BauhausUriBuilder bauhausUriBuilder = new BauhausUriBuilder(
                "http://bauhaus/publication/", "http://bauhaus/gestion/", p -> Optional.of("operations"));
        SeriesRepository seriesRepository = seriesRepository(mock(SeriesValidator.class), null, bauhausUriBuilder);
        Series series = new Series();
        series.setId("s2000");
        series.setPrefLabelLg1("Série de test");
        series.setSeeAlso(List.of(
                OperationsLink.of("p1", "indicator", null, null), OperationsLink.of("s3", "series", null, null)));

        seriesRepository.createRdfSeries(series, null, ValidationStatus.UNPUBLISHED);

        ArgumentCaptor<Model> captor = ArgumentCaptor.forClass(Model.class);
        verify(repositoryGestion).loadObjectWithReplaceLinks(any(), captor.capture());
        IRI seriesURI = iriFactory.objectIri(ObjectType.SERIES, "s2000");
        IRI linkedIndicator = RdfTriples.iri(bauhausUriBuilder.getCompleteUriGestion("indicator", "p1"));
        IRI linkedSeries = RdfTriples.iri(bauhausUriBuilder.getCompleteUriGestion("series", "s3"));
        Model model = captor.getValue();
        assertThat(model.contains(linkedIndicator, RDFS.SEEALSO, seriesURI, iriFactory.productsGraph()))
                .isTrue();
        assertThat(model.contains(linkedSeries, RDFS.SEEALSO, seriesURI, iriFactory.operationsGraph()))
                .isTrue();
    }

    @Test
    void createRdfSeries_writesEachThemeAsADctermsSubjectIri() throws RmesException {
        SeriesRepository seriesRepository = seriesRepository(mock(SeriesValidator.class), null);
        Series series = new Series();
        series.setId("s2000");
        series.setPrefLabelLg1("Série de test");
        series.setThemes(List.of("http://bauhaus/concepts/themes/th1", "http://bauhaus/concepts/themes/th2"));

        seriesRepository.createRdfSeries(series, null, ValidationStatus.UNPUBLISHED);

        ArgumentCaptor<Model> captor = ArgumentCaptor.forClass(Model.class);
        verify(repositoryGestion).loadObjectWithReplaceLinks(any(), captor.capture());
        IRI seriesURI = iriFactory.objectIri(ObjectType.SERIES, "s2000");
        List<Value> themes = captor.getValue().filter(seriesURI, DCTERMS.SUBJECT, null).stream()
                .map(Statement::getObject)
                .toList();
        assertThat(themes)
                .allMatch(IRI.class::isInstance, "every dcterms:subject object must be an IRI")
                .extracting(Value::stringValue)
                .containsExactlyInAnyOrder("http://bauhaus/concepts/themes/th1", "http://bauhaus/concepts/themes/th2");
    }

    @Test
    void getSeriesJsonById_returnsTheThemesOfTheSeries() throws RmesException {
        String themesQuery = operationSeriesQueries.getThemesBySeriesIri(
                iriFactory.objectIri(ObjectType.SERIES, "s2000").stringValue());
        when(repositoryGestion.getResponseAsObject(any())).thenReturn(new JSONObject(Map.of("id", "s2000")));
        when(repositoryGestion.getResponseAsArray(any())).thenReturn(new JSONArray());
        when(repositoryGestion.getResponseAsJSONList(any())).thenReturn(new JSONArray());
        when(repositoryGestion.getResponseAsJSONList(themesQuery))
                .thenReturn(new JSONArray(List.of("http://bauhaus/concepts/themes/th1")));

        JSONObject series = seriesRepository(null, null).getSeriesJsonById("s2000", EncodingType.XML);

        assertThat(JSONUtils.jsonArrayToList(series.getJSONArray("themes")))
                .containsExactly("http://bauhaus/concepts/themes/th1");
    }

    @Test
    void getSeriesById_whenTheStoredSeriesCannotBeMapped_shouldThrowInsteadOfReturningAnEmptySeries()
            throws RmesException {
        // Un texte ne se lit pas comme une liste d'opérations : avant, l'erreur était journalisée et
        // une série vide renvoyée à l'appelant (export SIMS, libellés des opérations…).
        when(repositoryGestion.getResponseAsObject(any()))
                .thenReturn(
                        new JSONObject(Map.of("id", "s2000", "operations", "not a list")),
                        new JSONObject(Map.of("id", "f1")));
        when(repositoryGestion.getResponseAsArray(any())).thenReturn(new JSONArray());
        when(repositoryGestion.getResponseAsJSONList(any())).thenReturn(new JSONArray());
        SeriesRepository seriesRepository = seriesRepository(null, null);

        assertThrows(RmesException.class, () -> seriesRepository.getSeriesById("s2000", EncodingType.XML));
    }

    @Test
    void addOperationLinksOrganization_writesIriPassthrough_whenLinkIdIsAlreadyAnIri() throws RmesException {
        assertOrganisationLinkWrittenAsIri("http://bauhaus/organisations/DG75-A001", DCTERMS.PUBLISHER);
    }

    @Test
    void addOperationLinksOrganization_resolvesLegacyIdViaLookup() throws RmesException {
        assertOrganisationLinkWrittenAsIri("DG75-A001", DCTERMS.CONTRIBUTOR);
    }

    /** Le lien d'organisation {@code linkId} est résolu par le lookup et écrit comme une IRI. */
    private void assertOrganisationLinkWrittenAsIri(String linkId, IRI predicate) throws RmesException {
        OrganisationLookup lookup = mock(OrganisationLookup.class);
        when(lookup.resolve(linkId)).thenReturn(Optional.of("http://bauhaus/organisations/DG75-A001"));
        SeriesRepository seriesRepository = seriesRepository(null, lookup);
        SimpleValueFactory vf = SimpleValueFactory.getInstance();
        IRI seriesURI = vf.createIRI("http://bauhaus/series/s1");
        Model model = new LinkedHashModel();
        OperationsLink link = new OperationsLink();
        link.id = linkId;

        seriesRepository.addOperationLinksOrganization(List.of(link), predicate, model, seriesURI, TEST_GRAPH);

        assertSingleIriObject(model, seriesURI, predicate, "http://bauhaus/organisations/DG75-A001");
    }

    @Test
    void setSeries_shouldNotRejectWith406_whenBodyContainsBothIdSimsAndOperations() {
        SeriesRepository seriesRepository = seriesRepository(null, null);
        try {
            seriesRepository.setSeries("1", command("Série", null, null, null, "sims-1"));
        } catch (RmesBadRequestException e) {
            if (e.getDetails().contains("A series cannot have both a Sims and Operation(s)")) {
                fail("La mise à jour d'une série combinant idSims et operations ne devrait plus lever 406 : "
                        + e.getDetails());
            }
        } catch (Exception _) {
            // d'autres exceptions sont attendues car les mocks ne couvrent pas tout le flow
        }
    }

    @Test
    void addCreators_writesEachCreatorAsAnIriTriple() {
        SeriesRepository seriesRepository = seriesRepository(null, null);
        SimpleValueFactory vf = SimpleValueFactory.getInstance();
        IRI seriesURI = vf.createIRI("http://bauhaus/series/s1");
        Model model = new LinkedHashModel();

        seriesRepository.addCreators(
                model,
                seriesURI,
                List.of("http://bauhaus/organisations/DG75-A001", "http://bauhaus/organisations/DG75-B002"),
                TEST_GRAPH);

        IRI dcCreator = vf.createIRI(DC.CREATOR.toString());
        List<Value> creators = model.filter(seriesURI, dcCreator, null).stream()
                .map(Statement::getObject)
                .toList();
        assertThat(creators)
                .hasSize(2)
                .allMatch(IRI.class::isInstance, "every dc:creator object must be an IRI, not a literal")
                .extracting(Value::stringValue)
                .containsExactlyInAnyOrder(
                        "http://bauhaus/organisations/DG75-A001", "http://bauhaus/organisations/DG75-B002");
    }

    @Test
    void setSeries_publishesSeriesSavedWithThePublicationIriAndBothLabels() throws RmesException {
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
        BauhausUriBuilder uriBuilder = mock(BauhausUriBuilder.class);
        when(uriBuilder.getCompleteUriPublication("series", "s1001"))
                .thenReturn("http://id.insee.fr/operations/serie/s1001");
        OperationsParentRepository parents = mock(OperationsParentRepository.class);
        when(parents.getFamOpSerValidationStatus("s1001")).thenReturn(ValidationStatus.UNPUBLISHED.getValue());
        SeriesRepository seriesRepository = new SeriesRepository(
                new BauhausLanguagesProperties("fr", "en"),
                repositoryGestion,
                null,
                null,
                operationsObjectMapper,
                parents,
                null,
                mock(LegacyDocumentationRepository.class),
                uriBuilder,
                mock(SeriesValidator.class),
                null,
                null,
                events,
                iriFactory);

        seriesRepository.setSeries("s1001", command("Recensement", "Census", "RP", "CENS", null));

        ArgumentCaptor<SeriesSaved> captor = ArgumentCaptor.forClass(SeriesSaved.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue())
                .isEqualTo(new SeriesSaved(
                        "http://id.insee.fr/operations/serie/s1001",
                        "s1001",
                        new BilingualLabel("Recensement", "Census"),
                        new BilingualLabel("RP", "CENS")));
    }

    @Test
    void setSeriesValidation_announcesThePublicationWithTheOperationsGraph() throws RmesException {
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
        SeriesPublication seriesPublication = mock(SeriesPublication.class);
        when(repositoryGestion.getResponseAsObject(any())).thenReturn(new JSONObject(Map.of("id", "s1001")));
        when(repositoryGestion.getResponseAsArray(any())).thenReturn(new JSONArray());
        when(repositoryGestion.getResponseAsJSONList(any())).thenReturn(new JSONArray());
        SeriesRepository seriesRepository = new SeriesRepository(
                new BauhausLanguagesProperties("fr", "en"),
                repositoryGestion,
                null,
                null,
                operationsObjectMapper,
                null,
                seriesPublication,
                null,
                null,
                null,
                operationSeriesQueries,
                null,
                events,
                iriFactory);

        seriesRepository.setSeriesValidation("s1001");

        ArgumentCaptor<ObjectPublished> captor = ArgumentCaptor.forClass(ObjectPublished.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue())
                .isEqualTo(new ObjectPublished(
                        iriFactory.objectIri(ObjectType.SERIES, "s1001"), iriFactory.operationsGraph()));
    }

    @Test
    void createSeries_publishesSeriesSaved() throws RmesException {
        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
        BauhausUriBuilder uriBuilder = mock(BauhausUriBuilder.class);
        when(uriBuilder.getCompleteUriPublication("series", "s1001"))
                .thenReturn("http://id.insee.fr/operations/serie/s1001");
        OperationsObjectMapper objectMapper = mock(OperationsObjectMapper.class);
        when(objectMapper.createId()).thenReturn("s1001");
        when(objectMapper.checkIfObjectExists(ObjectType.FAMILY, "f1")).thenReturn(true);
        SeriesRepository seriesRepository = new SeriesRepository(
                new BauhausLanguagesProperties("fr", "en"),
                repositoryGestion,
                null,
                null,
                objectMapper,
                null,
                null,
                null,
                uriBuilder,
                mock(SeriesValidator.class),
                null,
                null,
                events,
                iriFactory);

        seriesRepository.createSeries(commandInFamily("Recensement", "f1"));

        ArgumentCaptor<SeriesSaved> captor = ArgumentCaptor.forClass(SeriesSaved.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue().iri()).isEqualTo("http://id.insee.fr/operations/serie/s1001");
        assertThat(captor.getValue().prefLabel()).isEqualTo(new BilingualLabel("Recensement", null));
    }

    private static SeriesCommand command(
            String prefLabelLg1, String prefLabelLg2, String altLabelLg1, String altLabelLg2, String idSims) {
        return new SeriesCommand(
                prefLabelLg1,
                prefLabelLg2,
                altLabelLg1,
                altLabelLg2,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                idSims,
                null);
    }

    private static SeriesCommand commandInFamily(String prefLabelLg1, String familyId) {
        return new SeriesCommand(
                prefLabelLg1,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                familyId,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    private SeriesRepository seriesRepository(SeriesValidator validator, OrganisationLookup organisationLookup) {
        return seriesRepository(validator, organisationLookup, null);
    }

    private SeriesRepository seriesRepository(
            SeriesValidator validator, OrganisationLookup organisationLookup, BauhausUriBuilder bauhausUriBuilder) {
        return new SeriesRepository(
                new BauhausLanguagesProperties("fr", "en"),
                repositoryGestion,
                null,
                null,
                operationsObjectMapper,
                null,
                null,
                null,
                bauhausUriBuilder,
                validator,
                operationSeriesQueries,
                organisationLookup,
                null,
                iriFactory);
    }
}
