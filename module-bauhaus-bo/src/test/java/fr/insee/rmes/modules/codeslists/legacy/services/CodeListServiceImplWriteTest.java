package fr.insee.rmes.modules.codeslists.legacy.services;

import static fr.insee.rmes.modules.organisations.legacy.services.StoredRdfModels.objectsOf;
import static fr.insee.rmes.modules.organisations.legacy.services.StoredRdfModels.storedModel;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.core.JsonProcessingException;
import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.Constants;
import fr.insee.rmes.config.BauhausIriFactoryStub;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.RmesBadRequestException;
import fr.insee.rmes.exceptions.RmesNotFoundException;
import fr.insee.rmes.exceptions.errors.CodesListErrorCodes;
import fr.insee.rmes.graphdb.ontologies.INSEE;
import fr.insee.rmes.modules.codeslists.codeslists.infrastructure.graphdb.CodeListsQueries;
import fr.insee.rmes.modules.codeslists.codeslists.webservice.CodeRequest;
import fr.insee.rmes.modules.commons.configuration.swagger.model.code_list.CodeList;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import fr.insee.rmes.modules.shared_kernel.infrastructure.publication.ObjectPublished;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import java.util.List;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.vocabulary.DC;
import org.eclipse.rdf4j.model.vocabulary.PROV;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.SKOS;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

/**
 * Écriture d'une liste de codes, avec la vraie {@link BauhausIriFactory} : ce que ces tests vérifient, ce
 * sont les triplets produits, donc les IRI et les graphes doivent être ceux de la configuration
 * et non des bouchons.
 */
@ExtendWith(MockitoExtension.class)
class CodeListServiceImplWriteTest {

    @Mock
    RepositoryGestion repoGestion;

    @Mock
    CodeListsQueries codeListsQueries;

    @Mock
    CodeListPublication codeListPublication;

    @Mock
    ApplicationEventPublisher events;

    private static final BauhausIriFactory IRI_FACTORY = BauhausIriFactoryStub.stub("codes");

    private CodeListServiceImpl codeListService;

    @BeforeEach
    void initService() {
        codeListService = new CodeListServiceImpl(
                repoGestion,
                null,
                null,
                new BauhausLanguagesProperties("fr", "en"),
                null,
                codeListPublication,
                codeListsQueries,
                events,
                IRI_FACTORY);
    }

    @Test
    void shouldRejectAPartialCodeListWithoutAnyCode() {
        JSONObject codeList = fullCodeList().put("codes", new JSONObject());

        RmesException exception = assertThrows(
                RmesBadRequestException.class, () -> codeListService.validateCodeList(codeList, CodeListKind.PARTIAL));

        assertThat(exception.getDetails()).contains("A code list should contain at least one code");
    }

    @Test
    void shouldRejectAPartialCodeListWithoutACodesProperty() {
        JSONObject codeList = fullCodeList();

        RmesException exception = assertThrows(
                RmesBadRequestException.class, () -> codeListService.validateCodeList(codeList, CodeListKind.PARTIAL));

        assertThat(exception.getDetails()).contains("A code list should contain at least one code");
    }

    /** Une liste complète est identifiée par son IRI, sa notation et sa classe OWL : les trois ensemble. */
    @Test
    void shouldRejectAFullCodeListWhoseIdentityIsAlreadyTaken() throws RmesException {
        when(codeListsQueries.checkCodeListUnicity(anyString(), anyString(), anyString(), any(CodeListKind.class)))
                .thenReturn("unicity-query");
        when(repoGestion.getResponseAsBoolean("unicity-query")).thenReturn(true);

        RmesException exception = assertThrows(
                RmesBadRequestException.class,
                () -> codeListService.setCodesList(fullCodeList().toString(), CodeListKind.FULL));

        assertThat(exception.getDetails()).contains("The identifier, IRI and OWL class should be unique");
    }

    @Test
    void shouldCheckTheUnicityOfAPartialCodeListWithoutAnyOwlClass() throws RmesException {
        when(codeListsQueries.checkCodeListUnicity("id", "http://bauhaus/codes/id", "", CodeListKind.PARTIAL))
                .thenReturn("unicity-query");
        when(repoGestion.getResponseAsBoolean("unicity-query")).thenReturn(true);

        assertThrows(
                RmesBadRequestException.class,
                () -> codeListService.setCodesList(partialCodeListWithOneCode().toString(), CodeListKind.PARTIAL));
    }

    @Test
    void shouldRejectAnUpdateWhoseBodyCarriesAnotherId() {
        RmesException exception = assertThrows(
                RmesBadRequestException.class,
                () -> codeListService.setCodesList("another-id", fullCodeList().toString(), CodeListKind.FULL));

        assertThat(exception.getDetails()).contains("The id of the list should match the id of the url");
    }

    @Test
    void shouldRejectTheUpdateOfACodeListThatDoesNotExistYet() throws RmesException {
        when(codeListsQueries.getCodesListByIri(anyString())).thenReturn("by-iri-query");
        when(repoGestion.getResponseAsObject("by-iri-query")).thenReturn(new JSONObject());

        RmesException exception = assertThrows(
                RmesNotFoundException.class,
                () -> codeListService.setCodesList("id", fullCodeList().toString(), CodeListKind.FULL));

        assertThat(exception.getDetails()).contains("CodeList not found");
    }

    /** La date de création appartient à la base, pas au corps de la requête. */
    @Test
    void shouldKeepThePersistedCreationDateWhenUpdatingACodeList() throws RmesException {
        when(codeListsQueries.getCodesListByIri(anyString())).thenReturn("by-iri-query");
        when(repoGestion.getResponseAsObject("by-iri-query"))
                .thenReturn(new JSONObject().put(Constants.CREATED, "2020-01-01T10:00:00"));

        codeListService.setCodesList("id", fullCodeList().toString(), CodeListKind.FULL);

        assertThat(objectsOf(storedModel(repoGestion), org.eclipse.rdf4j.model.vocabulary.DCTERMS.CREATED))
                .containsExactly("2020-01-01T10:00:00");
    }

    @Test
    void shouldFlagAnAlreadyPublishedCodeListAsModified() throws RmesException {
        JSONObject codeList =
                fullCodeList().put(CodeListServiceImpl.VALIDATION_STATE, ValidationStatus.VALIDATED.getValue());

        codeListService.setCodesList(codeList.toString(), CodeListKind.FULL);

        assertThat(objectsOf(storedModel(repoGestion), INSEE.VALIDATION_STATE))
                .containsExactly(ValidationStatus.MODIFIED.getValue());
    }

    @Test
    void shouldStoreTheOptionalPropertiesOfAFullCodeList() throws RmesException {
        JSONObject codeList = fullCodeList()
                .put("disseminationStatus", "http://status")
                .put(Constants.DESCRIPTION_LG1, "description fr")
                .put(Constants.DESCRIPTION_LG2, "description en")
                .put(Constants.CREATOR, "http://creator")
                .put(Constants.CONTRIBUTOR, new JSONArray().put("http://contributor"));

        codeListService.setCodesList(codeList.toString(), CodeListKind.FULL);

        Model model = storedModel(repoGestion);
        assertThat(objectsOf(model, INSEE.DISSEMINATIONSTATUS)).containsExactly("http://status");
        assertThat(objectsOf(model, SKOS.DEFINITION)).containsExactlyInAnyOrder("description fr", "description en");
        assertThat(objectsOf(model, DC.CREATOR)).containsExactly("http://creator");
        assertThat(objectsOf(model, DC.CONTRIBUTOR)).containsExactly("http://contributor");
        assertThat(objectsOf(model, RDF.TYPE)).contains(SKOS.CONCEPT_SCHEME.stringValue());
    }

    @Test
    void shouldStoreThePartialCodeListAsACollectionOfItsCodesDerivedFromItsParent() throws RmesException {
        JSONObject codeList = partialCodeListWithOneCode().put("iriParent", "http://bauhaus/codes/parent");

        codeListService.setCodesList(codeList.toString(), CodeListKind.PARTIAL);

        Model model = storedModel(repoGestion);
        assertThat(objectsOf(model, RDF.TYPE)).contains(SKOS.COLLECTION.stringValue());
        assertThat(objectsOf(model, SKOS.MEMBER)).containsExactly("http://bauhaus/codes/id/A");
        assertThat(objectsOf(model, PROV.WAS_DERIVED_FROM)).containsExactly("http://bauhaus/codes/parent");
    }

    @Test
    void shouldNotLookUpTheUriOfACodeWhenTheNotationsAreMissing() throws RmesException {
        assertThat(codeListService.getCodeUri("", "code")).isNull();
        assertThat(codeListService.getCodeUri("notation", "")).isNull();
    }

    @Test
    void shouldReadTheUriOfACodeFromItsNotations() throws RmesException {
        when(codeListsQueries.getCodeUriByNotation("notation", "A")).thenReturn("code-uri-query");
        when(repoGestion.getResponseAsObject("code-uri-query"))
                .thenReturn(new JSONObject().put(Constants.URI, "http://bauhaus/codes/id/A"));

        assertThat(codeListService.getCodeUri("notation", "A")).isEqualTo("http://bauhaus/codes/id/A");
    }

    @Test
    void shouldReadACodeListByItsIri() throws RmesException {
        when(codeListsQueries.geCodesListByIRI("http://bauhaus/codes/id")).thenReturn("by-iri-query");
        when(repoGestion.getResponseAsArray("by-iri-query"))
                .thenReturn(new JSONArray().put(new JSONObject().put(Constants.ID, "id")));

        assertThat(codeListService.getCodesListByIRI("http://bauhaus/codes/id")).contains("\"id\":\"id\"");
    }

    private static JSONObject fullCodeList() {
        return new JSONObject()
                .put(Constants.ID, "id")
                .put(Constants.LABEL_LG1, "label fr")
                .put(Constants.LABEL_LG2, "label en")
                .put("lastListUriSegment", "id")
                .put("lastClassUriSegment", "Classe")
                .put("lastCodeUriSegment", "code");
    }

    private static JSONObject partialCodeListWithOneCode() {
        return new JSONObject()
                .put(Constants.ID, "id")
                .put(Constants.LABEL_LG1, "label fr")
                .put(Constants.LABEL_LG2, "label en")
                .put("codes", new JSONObject().put("A", new JSONObject().put("iri", "http://bauhaus/codes/id/A")));
    }

    @Test
    void shouldGroupTheCodesUnderTheirOwnListWhenSearching() throws RmesException, JsonProcessingException {
        when(codeListsQueries.getCodesListsForSearch(CodeListKind.FULL)).thenReturn("lists-query");
        when(codeListsQueries.getCodesForSearch(CodeListKind.FULL)).thenReturn("codes-query");
        when(repoGestion.getResponseAsArray("lists-query"))
                .thenReturn(new JSONArray().put(codeListForSearch("first")).put(codeListForSearch("second")));
        when(repoGestion.getResponseAsArray("codes-query"))
                .thenReturn(new JSONArray()
                        .put(new JSONObject().put(Constants.ID, "first").put("code", "A"))
                        .put(new JSONObject().put(Constants.ID, "second").put("code", "B")));

        List<CodeList> codeLists = codeListService.getDetailedCodesListForSearch(CodeListKind.FULL);

        assertThat(codeLists).hasSize(2);
        assertThat(codeLists.getFirst().codes).hasSize(1);
    }

    @Test
    void shouldRejectTheDeletionOfAPublishedCodeList() throws RmesException {
        stubDetailedPartialCodeList(
                new JSONObject()
                        .put("iri", "http://bauhaus/codes/id")
                        .put(CodeListServiceImpl.VALIDATION_STATE, ValidationStatus.VALIDATED.getValue()),
                new JSONArray());

        RmesException exception = assertThrows(
                RmesBadRequestException.class, () -> codeListService.deleteCodeList("id", CodeListKind.FULL));

        assertThat(exception.getDetails()).contains("Only unpublished codelist can be deleted");
    }

    @Test
    void shouldRejectTheDeletionOfAFullCodeListStillCarryingPartialOnes() throws RmesException {
        stubDetailedPartialCodeList(unpublishedCodeList(), new JSONArray());
        when(codeListsQueries.getPartialCodeListByParentUri("http://bauhaus/codes/id"))
                .thenReturn("partials-query");
        when(repoGestion.getResponseAsArray("partials-query"))
                .thenReturn(new JSONArray().put(new JSONObject().put(Constants.ID, "partial")));

        RmesException exception = assertThrows(
                RmesBadRequestException.class, () -> codeListService.deleteCodeList("id", CodeListKind.FULL));

        assertThat(exception.getDetails()).contains("Only codelist with partial codelists can be deleted");
    }

    @Test
    void shouldDeleteTheCodesOfAFullCodeListAlongWithTheListItself() throws RmesException {
        stubDetailedPartialCodeList(
                unpublishedCodeList(),
                new JSONArray().put(new JSONObject().put("code", "A").put("iri", "http://bauhaus/codes/id/A")));
        when(codeListsQueries.getPartialCodeListByParentUri("http://bauhaus/codes/id"))
                .thenReturn("partials-query");
        when(repoGestion.getResponseAsArray("partials-query")).thenReturn(new JSONArray());

        codeListService.deleteCodeList("id", CodeListKind.FULL);

        verify(repoGestion).deleteObject(RdfTriples.iri("http://bauhaus/codes/id/A"), null);
        verify(repoGestion).deleteObject(RdfTriples.iri("http://bauhaus/codes/id"), null);
    }

    @Test
    void shouldPublishTheCodeListAndItsCodesThenAnnounceThePublicationWithTheCodesListGraph() throws RmesException {
        stubDetailedPartialCodeList(unpublishedCodeList(), new JSONArray());

        codeListService.publishCodeList("id", CodeListKind.FULL);

        IRI codeListIri = RdfTriples.iriAsIs("http://bauhaus/codes/id");
        InOrder order = inOrder(codeListPublication, events);
        order.verify(codeListPublication).publishCodeListAndCodes(codeListIri, IRI_FACTORY.codesListGraph());
        ArgumentCaptor<ObjectPublished> event = ArgumentCaptor.forClass(ObjectPublished.class);
        order.verify(events).publishEvent(event.capture());
        assertThat(event.getValue())
                .isEqualTo(new ObjectPublished(codeListIri, RdfTriples.iriAsIs("http://rdf.insee.fr/graphes/codes")));
        verify(repoGestion, never()).objectValidation(any(), any());
    }

    @Test
    void shouldNotAnnounceThePublicationWhenTheCodeListCannotBePublished() throws RmesException {
        stubDetailedPartialCodeList(unpublishedCodeList(), new JSONArray());
        IRI codeListIri = RdfTriples.iriAsIs("http://bauhaus/codes/id");
        doThrow(new RmesNotFoundException(CodesListErrorCodes.CODE_LIST_UNKNOWN_ID, "CodeList not found", "id"))
                .when(codeListPublication)
                .publishCodeListAndCodes(codeListIri, IRI_FACTORY.codesListGraph());

        assertThrows(RmesNotFoundException.class, () -> codeListService.publishCodeList("id", CodeListKind.FULL));

        verify(events, never()).publishEvent(any());
    }

    @Test
    void shouldStoreTheDescriptionsOfAnAddedCode() throws RmesException {
        CodeRequest code = new CodeRequest("A", "label fr", "label en", "description fr", "description en");
        when(codeListsQueries.getCodeByNotation("id", "A")).thenReturn("code-query");
        when(repoGestion.getResponseAsObject("code-query")).thenReturn(new JSONObject());
        when(codeListsQueries.getDetailedCodeListByNotation("id")).thenReturn("detailed-query");
        when(repoGestion.getResponseAsObject("detailed-query"))
                .thenReturn(fullCodeList().put("iri", "http://bauhaus/codes/id"));

        codeListService.addCodeFromCodeList("id", code);

        assertThat(objectsOf(storedModel(repoGestion), SKOS.DEFINITION))
                .containsExactlyInAnyOrder("description fr", "description en");
    }

    @Test
    void shouldLinkAnAddedCodeToItsParentInBothDirections() throws RmesException {
        stubCodeListReadyForANewCode("A1");
        stubExistingCode("A");

        codeListService.addCodeFromCodeList("id", codeWithLinks("A1", List.of("A"), List.of()));

        Model model = storedModel(repoGestion);
        assertThat(model.contains(codeIri("A1"), SKOS.BROADER, codeIri("A"))).isTrue();
        assertThat(model.contains(codeIri("A"), SKOS.NARROWER, codeIri("A1"))).isTrue();
    }

    @Test
    void shouldLinkAnAddedCodeToItsChildInBothDirections() throws RmesException {
        stubCodeListReadyForANewCode("A1");
        stubExistingCode("A1.1");

        codeListService.addCodeFromCodeList("id", codeWithLinks("A1", List.of(), List.of("A1.1")));

        Model model = storedModel(repoGestion);
        assertThat(model.contains(codeIri("A1"), SKOS.NARROWER, codeIri("A1.1")))
                .isTrue();
        assertThat(model.contains(codeIri("A1.1"), SKOS.BROADER, codeIri("A1"))).isTrue();
    }

    @Test
    void shouldRejectACodeWhoseParentIsAlsoItsChild() throws RmesException {
        stubNoCodeYet("A1");

        RmesException exception = assertThrows(
                RmesBadRequestException.class,
                () -> codeListService.addCodeFromCodeList("id", codeWithLinks("A1", List.of("A"), List.of("A"))));

        assertThat(exception.getDetails()).contains("A code cannot be both parent and child of the same code");
        verify(repoGestion, never()).loadSimpleObject(any(), any(), any());
    }

    @Test
    void shouldRejectACodeLinkedToItself() throws RmesException {
        stubNoCodeYet("A1");

        RmesException exception = assertThrows(
                RmesBadRequestException.class,
                () -> codeListService.addCodeFromCodeList("id", codeWithLinks("A1", List.of("A1"), List.of())));

        assertThat(exception.getDetails()).contains("A code cannot be linked to itself");
        verify(repoGestion, never()).loadSimpleObject(any(), any(), any());
    }

    @Test
    void shouldRejectALinkToACodeMissingFromTheList() throws RmesException {
        stubNoCodeYet("A1");
        when(codeListsQueries.getCodeUriByNotation("id", "Z")).thenReturn("uri-of-Z");
        when(repoGestion.getResponseAsObject("uri-of-Z")).thenReturn(new JSONObject());

        RmesException exception = assertThrows(
                RmesBadRequestException.class,
                () -> codeListService.addCodeFromCodeList("id", codeWithLinks("A1", List.of("Z"), List.of())));

        assertThat(exception.getDetails())
                .contains("Linked code not found in this code list")
                .contains("Z");
        verify(repoGestion, never()).loadSimpleObject(any(), any(), any());
    }

    /** Sans cette purge, les parents et enfants d'un code supprimé ou réécrit gardent un lien vers lui. */
    @Test
    void shouldRemoveTheLinksOtherCodesHoldTowardADeletedCode() throws RmesException {
        when(codeListsQueries.getCodeByNotation("id", "A1")).thenReturn("code-query");
        when(repoGestion.getResponseAsObject("code-query")).thenReturn(new JSONObject().put("labelLg1", "A1"));
        stubDetailedCodeList();

        codeListService.deleteCodeFromCodeList("id", "A1");

        verify(repoGestion).deleteObject(codeIri("A1"), null);
        verify(repoGestion)
                .deleteTripletByPredicateAndValue(
                        null, SKOS.BROADER, IRI_FACTORY.codesListGraph(), null, codeIri("A1"));
        verify(repoGestion)
                .deleteTripletByPredicateAndValue(
                        null, SKOS.NARROWER, IRI_FACTORY.codesListGraph(), null, codeIri("A1"));
    }

    private void stubCodeListReadyForANewCode(String code) throws RmesException {
        stubNoCodeYet(code);
        stubDetailedCodeList();
    }

    private void stubNoCodeYet(String code) throws RmesException {
        when(codeListsQueries.getCodeByNotation("id", code)).thenReturn("code-query");
        when(repoGestion.getResponseAsObject("code-query")).thenReturn(new JSONObject());
    }

    private void stubDetailedCodeList() throws RmesException {
        when(codeListsQueries.getDetailedCodeListByNotation("id")).thenReturn("detailed-query");
        when(repoGestion.getResponseAsObject("detailed-query"))
                .thenReturn(fullCodeList().put("iri", "http://bauhaus/codes/id"));
    }

    private void stubExistingCode(String code) throws RmesException {
        when(codeListsQueries.getCodeUriByNotation("id", code)).thenReturn("uri-of-" + code);
        when(repoGestion.getResponseAsObject("uri-of-" + code))
                .thenReturn(new JSONObject().put(Constants.URI, codeIri(code).stringValue()));
    }

    private static CodeRequest codeWithLinks(String code, List<String> broader, List<String> narrower) {
        return new CodeRequest(code, "label fr", "label en", null, null, broader, narrower);
    }

    private static IRI codeIri(String code) {
        return IRI_FACTORY.codeList("code/" + code);
    }

    private void stubDetailedPartialCodeList(JSONObject codeList, JSONArray codes) throws RmesException {
        when(codeListsQueries.getDetailedCodeListByNotation("id")).thenReturn("detailed-query");
        when(repoGestion.getResponseAsObject("detailed-query")).thenReturn(codeList);
        when(codeListsQueries.getDetailedCodes("id", CodeListKind.PARTIAL, null, 0, 0, null))
                .thenReturn("detailed-codes-query");
        when(repoGestion.getResponseAsArray("detailed-codes-query")).thenReturn(codes);
    }

    private static JSONObject unpublishedCodeList() {
        return new JSONObject()
                .put("iri", "http://bauhaus/codes/id")
                .put(CodeListServiceImpl.VALIDATION_STATE, ValidationStatus.UNPUBLISHED.getValue());
    }

    private static JSONObject codeListForSearch(String id) {
        return new JSONObject()
                .put(Constants.ID, id)
                .put("uri", "http://bauhaus/codes/" + id)
                .put(Constants.LABEL_LG1, "label fr")
                .put(Constants.LABEL_LG2, "label en");
    }
}
