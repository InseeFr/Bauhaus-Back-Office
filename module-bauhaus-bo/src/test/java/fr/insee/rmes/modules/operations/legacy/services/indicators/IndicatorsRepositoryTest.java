package fr.insee.rmes.modules.operations.legacy.services.indicators;

import static fr.insee.rmes.modules.operations.legacy.services.OperationsRdfModelAssertions.assertAbstractsWrittenAsPlainMarkdownLiterals;
import static fr.insee.rmes.modules.operations.legacy.services.OperationsRdfModelAssertions.assertSingleIriObject;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

import fr.insee.rmes.AppSpringBootTest;
import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.RmesBadRequestException;
import fr.insee.rmes.exceptions.errors.IndicatorErrorCode;
import fr.insee.rmes.graphdb.ObjectType;
import fr.insee.rmes.graphdb.ontologies.ADMS;
import fr.insee.rmes.modules.codeslists.legacy.services.CodeListService;
import fr.insee.rmes.modules.commons.legacy.model.links.OperationsLink;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausUriBuilder;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.operations.indicators.domain.model.IndicatorLink;
import fr.insee.rmes.modules.operations.indicators.domain.model.commands.IndicatorCommand;
import fr.insee.rmes.modules.operations.legacy.model.Indicator;
import fr.insee.rmes.modules.operations.legacy.queries.OperationIndicatorsQueries;
import fr.insee.rmes.modules.operations.legacy.services.famopeserind_utils.OperationsObjectMapper;
import fr.insee.rmes.modules.organisations.legacy.services.OrganisationLookup;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import fr.insee.rmes.modules.shared_kernel.infrastructure.publication.ObjectPublished;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import java.util.ArrayList;
import java.util.List;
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
class IndicatorsRepositoryTest {
    @Mock
    private RepositoryGestion repositoryGestion;

    @Mock
    private OperationIndicatorsQueries operationIndicatorsQueries;

    @Mock
    private IndicatorPublication indicatorPublication;

    @Mock
    private ApplicationEventPublisher events;

    @Autowired
    private OperationsObjectMapper operationsObjectMapper;

    @Autowired
    private BauhausIriFactory iriFactory;

    @Test
    void shouldThrowExceptionIfWasGeneratedByNull() throws RmesException {
        assertRejectedAsNotLinkedToASeries(null);
    }

    @Test
    void shouldThrowExceptionIfWasGeneratedByEmpty() throws RmesException {
        assertRejectedAsNotLinkedToASeries(List.of());
    }

    private void assertRejectedAsNotLinkedToASeries(List<IndicatorLink> wasGeneratedBy) throws RmesException {
        IndicatorsRepository indicatorsRepository = spy(indicatorsRepository(null, null));
        doReturn("p1000").when(indicatorsRepository).createID();

        Exception exception = assertThrows(
                Exception.class,
                () -> indicatorsRepository.setIndicator(command("prefLabelLg1", null, wasGeneratedBy)));
        assertThat(exception).isInstanceOfAny(RmesBadRequestException.class, RmesException.class);
        assertThat(((RmesException) exception).getDetails()).contains("An indicator should be linked to a series.");
    }

    /** Une commande minimale : seul le libellé principal est un invariant du domaine. */
    private static IndicatorCommand command(
            String prefLabelLg1, String prefLabelLg2, List<IndicatorLink> wasGeneratedBy) {
        return new IndicatorCommand(
                prefLabelLg1,
                prefLabelLg2,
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
                wasGeneratedBy,
                null,
                null,
                null);
    }

    @Test
    void shouldThrowExceptionIfLabelLg1Exist() throws RmesException {
        when(operationIndicatorsQueries.checkPrefLabelUnicity("p1001", "prefLabelLg1", "fr"))
                .thenReturn("query");
        when(repositoryGestion.getResponseAsBoolean("query")).thenReturn(true);
        RmesBadRequestException exception = rejectionOfIndicatorWithBothLabels();
        assertThat(exception.getDetails()).contains("This prefLabelLg1 is already used by another indicator.");
        assertThat(new JSONObject(exception.getDetails()).getString("code"))
                .isEqualTo(IndicatorErrorCode.EXISTING_PREF_LABEL_LG1);
    }

    @Test
    void shouldThrowExceptionIfLabelLg2Exist() throws RmesException {
        when(operationIndicatorsQueries.checkPrefLabelUnicity("p1001", "prefLabelLg1", "fr"))
                .thenReturn("query1");
        when(operationIndicatorsQueries.checkPrefLabelUnicity("p1001", "prefLabelLg2", "en"))
                .thenReturn("query2");
        when(repositoryGestion.getResponseAsBoolean("query1")).thenReturn(false);
        when(repositoryGestion.getResponseAsBoolean("query2")).thenReturn(true);
        RmesBadRequestException exception = rejectionOfIndicatorWithBothLabels();
        assertThat(exception.getDetails()).contains("This prefLabelLg2 is already used by another indicator.");
        assertThat(new JSONObject(exception.getDetails()).getString("code"))
                .isEqualTo(IndicatorErrorCode.EXISTING_PREF_LABEL_LG2);
    }

    private RmesBadRequestException rejectionOfIndicatorWithBothLabels() throws RmesException {
        when(repositoryGestion.getResponseAsObject(any())).thenReturn(new JSONObject().put(Constants.ID, "p1000"));

        IndicatorsRepository indicatorsRepository = indicatorsRepository(operationIndicatorsQueries, null);
        return assertThrows(
                RmesBadRequestException.class, () -> indicatorsRepository.setIndicator(indicatorWithBothLabels()));
    }

    private static IndicatorCommand indicatorWithBothLabels() {
        return command("prefLabelLg1", "prefLabelLg2", List.of(new IndicatorLink(null, null)));
    }

    @Test
    void shouldAddAbstractPropertyAsPlainMarkdownLiterals() {
        IndicatorsRepository indicatorsRepository = indicatorsRepository(null, null);

        var indicator = new Indicator();
        indicator.setId("1");
        indicator.setAbstractLg1("AbstractLg1");
        indicator.setAbstractLg2("AbstractLg1");
        IRI familyIri = SimpleValueFactory.getInstance().createIRI("http://purl.org/dc/dcmitype/" + indicator.getId());

        assertAbstractsWrittenAsPlainMarkdownLiterals(familyIri, indicatorsRepository::addMulltiLangValues);
    }

    @Test
    void givenBuildIndicatorFromJson_whenCorrectRequest_thenResponseIsOk() {
        String json =
                "{\"idSims\":\"1779\",\"wasGeneratedBy\":[{\"labelLg2\":\"Other indexes\",\"labelLg1\":\"Autres indicateurs\",\"id\":\"s1034\"}],\"abstractLg1\":\"Le nombre d'immatriculations de voitures particulières neuves permet de suivre l'évolution du marché automobile français et constitue l'un des indicateurs permettant de calculer la consommation des ménages en automobile.\",\"prefLabelLg1\":\"Immatriculations de voitures particulières neuves\",\"abstractLg2\":\"The number of new private car registrations is used to monitor the trends on the French automobile market and constitutes one of the indicators used to calculate household automobile consumption.\",\"prefLabelLg2\":\"New private car registrations\",\"creators\":[],\"publishers\":[],\"id\":\"p1638\",\"contributors\":[]}  ";
        JSONObject jsonIndicator = new JSONObject(json);
        Indicator indicator = initIndicator();

        IndicatorsRepository indicatorsRepository = indicatorsRepository(null, null);

        Indicator indicatorByApp = indicatorsRepository.buildIndicatorFromJson(jsonIndicator);
        assertThat(indicator).usingRecursiveComparison().isEqualTo(indicatorByApp);
    }

    public Indicator initIndicator() {
        Indicator indicator = new Indicator();
        indicator.setId("p1638");
        indicator.setIdSims("1779");

        indicator.setAbstractLg1(
                "Le nombre d'immatriculations de voitures particulières neuves permet de suivre l'évolution du marché automobile français et constitue l'un des indicateurs permettant de calculer la consommation des ménages en automobile.");
        indicator.setAbstractLg2(
                "The number of new private car registrations is used to monitor the trends on the French automobile market and constitutes one of the indicators used to calculate household automobile consumption.");
        indicator.setPrefLabelLg1("Immatriculations de voitures particulières neuves");
        indicator.setPrefLabelLg2("New private car registrations");

        List<String> creators = new ArrayList<>();
        indicator.setCreators(creators);

        List<String> pubList = new ArrayList<>();
        indicator.setPublishers(pubList);

        List<String> contrList = new ArrayList<>();
        indicator.setContributors(contrList);

        OperationsLink wgb = OperationsLink.of("s1034", null, "Autres indicateurs", "Other indexes");
        List<OperationsLink> wgbList = new ArrayList<>();
        wgbList.add(wgb);
        indicator.setWasGeneratedBy(wgbList);
        return indicator;
    }

    @Test
    void createID_returnsP1_whenNoIndicatorExistsInProductsGraph() throws RmesException {
        assertCreatedIdIsP1WhenTheLastIdIs(new JSONObject());
    }

    @Test
    void createID_returnsP1_whenLastIdIsUndefined() throws RmesException {
        assertCreatedIdIsP1WhenTheLastIdIs(new JSONObject().put(Constants.ID, Constants.UNDEFINED));
    }

    private void assertCreatedIdIsP1WhenTheLastIdIs(JSONObject lastId) throws RmesException {
        IndicatorsRepository indicatorsRepository = indicatorsRepository(operationIndicatorsQueries, null);
        when(operationIndicatorsQueries.lastID()).thenReturn("query");
        when(repositoryGestion.getResponseAsObject("query")).thenReturn(lastId);

        String id = indicatorsRepository.createID();

        assertThat(id).isEqualTo("p1");
    }

    @Test
    void validate_throwsBadRequest_whenAnOrganisationIsUnknown() throws RmesException {
        OrganisationLookup lookup = mock(OrganisationLookup.class);
        when(lookup.findUnknown(any())).thenReturn(List.of("http://bauhaus/organisations/MISSING"));
        when(repositoryGestion.getResponseAsBoolean(any())).thenReturn(false);
        IndicatorsRepository indicatorsRepository = indicatorsRepository(operationIndicatorsQueries, lookup);

        Indicator indicator = new Indicator();
        OperationsLink wgb = OperationsLink.of("s1", null, "Series", "Series");
        indicator.setWasGeneratedBy(List.of(wgb));
        indicator.setCreators(List.of("http://bauhaus/organisations/MISSING"));

        Exception exception =
                assertThrows(RmesBadRequestException.class, () -> indicatorsRepository.validate(indicator));
        assertThat(((RmesException) exception).getDetails()).contains("MISSING");
    }

    private static final IRI TEST_GRAPH = SimpleValueFactory.getInstance().createIRI("http://test/products");

    @Test
    void createRdfIndicator_addsAdmsIdentifierTriple() throws RmesException {
        CodeListService codeListService = mock(CodeListService.class);
        when(codeListService.getCodeUri(any(), any())).thenReturn("http://bauhaus/codes/freq/A");
        when(repositoryGestion.getResponseAsBoolean(any())).thenReturn(false);
        BauhausUriBuilder bauhausUriBuilder = new BauhausUriBuilder(
                "http://bauhaus/publication/", "http://bauhaus/gestion/", p -> Optional.of("operations"));
        IndicatorsRepository indicatorsRepository =
                indicatorsRepository(codeListService, bauhausUriBuilder, operationIndicatorsQueries, null);

        Indicator indicator = Indicator.of("p2000");
        indicator.setPrefLabelLg1("Indicateur de test");
        indicator.setWasGeneratedBy(List.of(OperationsLink.of("s1", "series", "Série", "Series")));

        indicatorsRepository.createRdfIndicator(indicator, ValidationStatus.UNPUBLISHED);

        ArgumentCaptor<Model> captor = ArgumentCaptor.forClass(Model.class);
        verify(repositoryGestion).loadObjectWithReplaceLinks(any(), captor.capture());
        IRI indicURI = iriFactory.objectIri(ObjectType.INDICATOR, "p2000");
        assertThat(captor.getValue().filter(indicURI, ADMS.HAS_IDENTIFIER, null).objects())
                .containsExactly(SimpleValueFactory.getInstance().createLiteral("p2000"));
    }

    @Test
    void createRdfIndicator_writesTheSeeAlsoLinkBackFromTheLinkedSeries() throws RmesException {
        CodeListService codeListService = mock(CodeListService.class);
        when(codeListService.getCodeUri(any(), any())).thenReturn("http://bauhaus/codes/freq/A");
        when(repositoryGestion.getResponseAsBoolean(any())).thenReturn(false);
        BauhausUriBuilder bauhausUriBuilder = new BauhausUriBuilder(
                "http://bauhaus/publication/", "http://bauhaus/gestion/", p -> Optional.of("operations"));
        IndicatorsRepository indicatorsRepository =
                indicatorsRepository(codeListService, bauhausUriBuilder, operationIndicatorsQueries, null);

        Indicator indicator = Indicator.of("p2000");
        indicator.setPrefLabelLg1("Indicateur de test");
        indicator.setWasGeneratedBy(List.of(OperationsLink.of("s1", "series", "Série", "Series")));
        indicator.setSeeAlso(List.of(OperationsLink.of("s3", "series", null, null)));

        indicatorsRepository.createRdfIndicator(indicator, ValidationStatus.UNPUBLISHED);

        ArgumentCaptor<Model> captor = ArgumentCaptor.forClass(Model.class);
        verify(repositoryGestion).loadObjectWithReplaceLinks(any(), captor.capture());
        IRI linkedSeries = RdfTriples.iri(bauhausUriBuilder.getCompleteUriGestion("series", "s3"));
        IRI indicURI = iriFactory.objectIri(ObjectType.INDICATOR, "p2000");
        assertThat(captor.getValue().contains(linkedSeries, RDFS.SEEALSO, indicURI, iriFactory.operationsGraph()))
                .isTrue();
    }

    @Test
    void addCreators_writesEachCreatorAsAnIriTriple() {
        IndicatorsRepository indicatorsRepository = indicatorsRepository(null, null);
        SimpleValueFactory vf = SimpleValueFactory.getInstance();
        IRI indicURI = vf.createIRI("http://bauhaus/indicators/i1");
        Model model = new LinkedHashModel();

        indicatorsRepository.addCreators(
                model,
                indicURI,
                List.of("http://bauhaus/organisations/DG75-A001", "http://bauhaus/organisations/DG75-B002"),
                TEST_GRAPH);

        IRI dcCreator = vf.createIRI(DC.CREATOR.toString());
        List<Value> creators = model.filter(indicURI, dcCreator, null).stream()
                .map(Statement::getObject)
                .toList();
        assertThat(creators).hasSize(2);
        assertThat(creators.get(0)).isInstanceOf(IRI.class);
        assertThat(creators.get(1)).isInstanceOf(IRI.class);
    }

    @Test
    void addOrganisationLinks_writesIriPassthrough_whenLinkIdIsAlreadyAnIri() throws RmesException {
        OrganisationLookup lookup = mock(OrganisationLookup.class);
        when(lookup.resolve("http://bauhaus/organisations/DG75-A001"))
                .thenReturn(Optional.of("http://bauhaus/organisations/DG75-A001"));
        IndicatorsRepository indicatorsRepository = indicatorsRepository(null, lookup);
        SimpleValueFactory vf = SimpleValueFactory.getInstance();
        IRI indicURI = vf.createIRI("http://bauhaus/indicators/i1");
        Model model = new LinkedHashModel();

        indicatorsRepository.addOrganisationLinks(
                List.of("http://bauhaus/organisations/DG75-A001"), DCTERMS.CONTRIBUTOR, model, indicURI, TEST_GRAPH);

        assertSingleIriObject(model, indicURI, DCTERMS.CONTRIBUTOR, "http://bauhaus/organisations/DG75-A001");
    }

    /**
     * La lecture d'un indicateur rassemble, autour de la requête principale, ses liens vers les
     * autres objets et les organisations qui le créent, le publient et y contribuent.
     */
    @Test
    void shouldReadTheIndicatorWithItsLinksAndItsOrganisations() throws RmesException {
        IndicatorsRepository indicatorsRepository = indicatorsRepository();
        when(operationIndicatorsQueries.checkIfExists("p1000")).thenReturn("exists-query");
        when(repositoryGestion.getResponseAsBoolean("exists-query")).thenReturn(true);
        when(operationIndicatorsQueries.indicatorQuery("p1000")).thenReturn("indicator-query");
        when(repositoryGestion.getResponseAsObject("indicator-query"))
                .thenReturn(new JSONObject().put("prefLabelLg1", "label fr"));
        when(operationIndicatorsQueries.indicatorLinks(eq("p1000"), any(IRI.class)))
                .thenReturn("links-query");
        when(repositoryGestion.getResponseAsArray("links-query"))
                .thenReturn(new JSONArray()
                        .put(new JSONObject().put(Constants.ID, "s1000").put("type", "http://type/serie")));
        when(operationIndicatorsQueries.getCreatorsById("p1000")).thenReturn("creators-query");
        when(repositoryGestion.getResponseAsJSONList("creators-query"))
                .thenReturn(new JSONArray().put("http://creator"));
        when(operationIndicatorsQueries.getPublishersById("p1000")).thenReturn("publishers-query");
        when(repositoryGestion.getResponseAsJSONList("publishers-query"))
                .thenReturn(new JSONArray().put("http://publisher"));
        when(operationIndicatorsQueries.getContributorsById("p1000")).thenReturn("contributors-query");
        when(repositoryGestion.getResponseAsJSONList("contributors-query"))
                .thenReturn(new JSONArray().put("http://contributor"));

        JSONObject indicator = indicatorsRepository.getIndicatorJsonById("p1000");

        assertThat(indicator.getString(Constants.ID)).isEqualTo("p1000");
        assertThat(indicator.getJSONArray(Constants.CREATORS).getString(0)).isEqualTo("http://creator");
        assertThat(indicator.getJSONArray(Constants.PUBLISHERS).getString(0)).isEqualTo("http://publisher");
        assertThat(indicator.getJSONArray(Constants.CONTRIBUTORS).getString(0)).isEqualTo("http://contributor");
        assertThat(indicator.getJSONArray(DCTERMS.REPLACES.getLocalName()).length())
                .isEqualTo(1);
    }

    @Test
    void shouldRejectTheReadOfAnIndicatorThatDoesNotExist() throws RmesException {
        IndicatorsRepository indicatorsRepository = indicatorsRepository();
        when(operationIndicatorsQueries.checkIfExists("p9999")).thenReturn("exists-query");
        when(repositoryGestion.getResponseAsBoolean("exists-query")).thenReturn(false);

        RmesException exception =
                assertThrows(RmesException.class, () -> indicatorsRepository.getIndicatorJsonById("p9999"));

        assertThat(exception.getStatus()).isEqualTo(404);
    }

    @Test
    void shouldAnnounceThePublicationWithTheProductsGraph() throws RmesException {
        IndicatorsRepository indicatorsRepository = spy(indicatorsRepository());
        Indicator indicator = new Indicator();
        doReturn(indicator).when(indicatorsRepository).getIndicatorById("p1000", false);

        indicatorsRepository.validateIndicator("p1000");

        ArgumentCaptor<ObjectPublished> event = ArgumentCaptor.forClass(ObjectPublished.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue())
                .isEqualTo(new ObjectPublished(
                        iriFactory.objectIri(ObjectType.INDICATOR, "p1000"),
                        SimpleValueFactory.getInstance().createIRI("http://rdf.insee.fr/graphes/produits")));
    }

    @Test
    void shouldNeitherPublishNorAnnounceAnIndicatorWhoseSeriesAreNotPublished() throws RmesException {
        IndicatorsRepository indicatorsRepository = spy(indicatorsRepository());
        Indicator indicator = new Indicator();
        doReturn(indicator).when(indicatorsRepository).getIndicatorById("p1000", false);
        doThrow(RmesBadRequestException.coded(
                        IndicatorErrorCode.VALIDATION_UNVALIDATED_SERIES,
                        "An indicator can be published if and only if all parent series have been published."))
                .when(indicatorPublication)
                .validate(indicator);

        assertThrows(RmesBadRequestException.class, () -> indicatorsRepository.validateIndicator("p1000"));

        verify(indicatorPublication, never()).publish(any());
        verifyNoInteractions(events);
    }

    private IndicatorsRepository indicatorsRepository() {
        return indicatorsRepository(operationIndicatorsQueries, null);
    }

    private IndicatorsRepository indicatorsRepository(
            OperationIndicatorsQueries indicatorsQueries, OrganisationLookup organisationLookup) {
        return indicatorsRepository(null, null, indicatorsQueries, organisationLookup);
    }

    private IndicatorsRepository indicatorsRepository(
            CodeListService codeListService,
            BauhausUriBuilder bauhausUriBuilder,
            OperationIndicatorsQueries indicatorsQueries,
            OrganisationLookup organisationLookup) {
        return new IndicatorsRepository(
                repositoryGestion,
                codeListService,
                null,
                indicatorPublication,
                operationsObjectMapper,
                null,
                null,
                bauhausUriBuilder,
                new BauhausLanguagesProperties("fr", "en"),
                indicatorsQueries,
                organisationLookup,
                events,
                iriFactory);
    }
}
