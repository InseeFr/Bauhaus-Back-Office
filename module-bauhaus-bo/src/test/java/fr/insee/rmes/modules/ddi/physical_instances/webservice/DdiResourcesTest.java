package fr.insee.rmes.modules.ddi.physical_instances.webservice;

import static fr.insee.rmes.modules.ddi.physical_instances.webservice.DdiResourcesTestSupport.assertBodyOfSize;
import static fr.insee.rmes.modules.ddi.physical_instances.webservice.DdiResourcesTestSupport.assertOkListOfSize;
import static fr.insee.rmes.modules.ddi.physical_instances.webservice.DdiResourcesTestSupport.givenStampUserReadingPhysicalInstances;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausUriBuilder;
import fr.insee.rmes.modules.commons.webservice.UnexpectedErrorHandler;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.*;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDI3toDDI4ConverterService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDI4toDDI3ConverterService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIItemConvertService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.Ddi4SchemaService;
import fr.insee.rmes.modules.ddi.physical_instances.webservice.response.CodeListSummaryResponse;
import fr.insee.rmes.modules.ddi.physical_instances.webservice.response.OperationStudyUnitResponse;
import fr.insee.rmes.modules.ddi.physical_instances.webservice.response.PartialPhysicalInstanceResponse;
import fr.insee.rmes.modules.ddi.physical_instances.webservice.response.PhysicalInstanceParentsResponse;
import fr.insee.rmes.modules.ddi.physical_instances.webservice.response.PhysicalInstanceSearchResponse;
import fr.insee.rmes.modules.users.domain.exceptions.MissingUserInformationException;
import fr.insee.rmes.modules.users.domain.model.RBAC;
import fr.insee.rmes.modules.users.domain.model.User;
import fr.insee.rmes.modules.users.domain.port.clientside.UserService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith({MockitoExtension.class, LocalhostRequestContextExtension.class})
class DdiResourcesTest {

    @Mock
    private DDIService ddiService;

    @Mock
    private DDI4toDDI3ConverterService ddi4toDdi3ConverterService;

    @Mock
    private DDI3toDDI4ConverterService ddi3toDdi4ConverterService;

    @Mock
    private DDIItemConvertService ddiItemConvertService;

    @Mock
    private UserService userService;

    @Mock
    private BauhausUriBuilder bauhausUriBuilder;

    private DdiResources ddiResources;

    @BeforeEach
    void setUp() {
        ddiResources = new DdiResources(
                ddiService,
                ddi4toDdi3ConverterService,
                ddi3toDdi4ConverterService,
                ddiItemConvertService,
                userService,
                bauhausUriBuilder,
                mock(Ddi4SchemaService.class));
    }

    private void givenReadStrategy(RBAC.Strategy strategy) {
        when(userService.computeStrategy(any(), eq(RBAC.Module.DDI_PHYSICALINSTANCE), eq(RBAC.Privilege.READ)))
                .thenReturn(strategy);
    }

    @Test
    void shouldGetPhysicalInstances() {
        givenReadStrategy(RBAC.Strategy.ALL);
        List<PartialPhysicalInstance> expectedInstances = new ArrayList<>();
        expectedInstances.add(new PartialPhysicalInstance("pi-1", "Physical Instance 1", new Date(), "fr.insee"));
        expectedInstances.add(new PartialPhysicalInstance("pi-2", "Physical Instance 2", new Date(), "fr.insee"));
        when(ddiService.getPhysicalInstances()).thenReturn(expectedInstances);

        ResponseEntity<List<PartialPhysicalInstanceResponse>> response = ddiResources.getPhysicalInstances(null);

        List<PartialPhysicalInstanceResponse> result = assertOkListOfSize(response, 2);

        // Verify first instance data and links
        assertEquals("pi-1", result.getFirst().getId());
        assertEquals("Physical Instance 1", result.getFirst().getLabel());
        assertNotNull(result.getFirst().getLinks());
        assertEquals(1, result.getFirst().getLinks().toList().size());
        assertEquals(
                "http://localhost:8080/ddi/physical-instance/fr.insee/pi-1",
                result.getFirst().getRequiredLink("self").getHref());

        // Verify second instance data and links
        assertEquals("pi-2", result.get(1).getId());
        assertEquals("Physical Instance 2", result.get(1).getLabel());
        assertNotNull(result.get(1).getLinks());
        assertEquals(1, result.get(1).getLinks().toList().size());
        assertEquals(
                "http://localhost:8080/ddi/physical-instance/fr.insee/pi-2",
                result.get(1).getRequiredLink("self").getHref());

        verify(ddiService).getPhysicalInstances();
    }

    @Test
    void shouldGetDdi4PhysicalInstance() {
        // Given
        String agencyId = "fr.insee";
        String id = "9a7f1abd-10ec-48f3-975f-fcfedb7dc4cd";
        Ddi4Response expectedResponse = createMockDdi4Response();
        when(ddiService.getDdi4PhysicalInstance(agencyId, id)).thenReturn(expectedResponse);

        // When
        ResponseEntity<Ddi4Response> result = ddiResources.getDdi4PhysicalInstance(agencyId, id);

        // Then
        Ddi4Response responseBody = assertOkDdi4Json(result);
        assertEquals(1, responseBody.physicalInstance().size());
        assertEquals(1, responseBody.dataRelationship().size());
        assertEquals(
                "9a7f1abd-10ec-48f3-975f-fcfedb7dc4cd",
                responseBody.physicalInstance().get(0).id());

        verify(ddiService).getDdi4PhysicalInstance(agencyId, id);
    }

    @Test
    void getPhysicalInstanceCodesLists_usesDedicatedServiceCallAndMapsLabel() {
        // Le endpoint /codeslists doit interroger une méthode dédiée du service
        // (la PI complète n'inclut plus les CodeList) puis transformer la liste en
        // CodeListSummaryResponse(agencyId, id, label).
        String agencyId = "fr.insee";
        String id = "pi-1";
        Ddi4CodeList codeList = new Ddi4CodeList(
                Ddi4CodeList.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:cl-1:1",
                agencyId,
                "cl-1",
                "1",
                LangStrings.of("fr-FR", "ma cl"),
                null,
                List.of());
        when(ddiService.getPhysicalInstanceCodeLists(agencyId, id)).thenReturn(List.of(codeList));

        ResponseEntity<List<CodeListSummaryResponse>> result = ddiResources.getPhysicalInstanceCodesLists(agencyId, id);

        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(MediaType.APPLICATION_JSON, result.getHeaders().getContentType());
        List<CodeListSummaryResponse> body = result.getBody();
        assertNotNull(body);
        assertEquals(1, body.size());
        assertEquals("cl-1", body.get(0).id());
        assertEquals(agencyId, body.get(0).agencyId());
        assertEquals("ma cl", body.get(0).label());

        verify(ddiService).getPhysicalInstanceCodeLists(agencyId, id);
        verify(ddiService, never()).getDdi4PhysicalInstance(anyString(), anyString());
    }

    @Test
    void shouldGetMutualizedCodesList() {
        // Given
        String agencyId = "fr.insee";
        String id = "fc65a527-a04b-4505-85de-0a181e54dbad";
        Ddi4Response expectedResponse = createMockDdi4Response();
        when(ddiService.getMutualizedCodesList(agencyId, id)).thenReturn(expectedResponse);

        // When
        ResponseEntity<Ddi4Response> result = ddiResources.getMutualizedCodesList(agencyId, id);

        // Then
        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(MediaType.APPLICATION_JSON, result.getHeaders().getContentType());
        assertEquals(expectedResponse, result.getBody());
        verify(ddiService).getMutualizedCodesList(agencyId, id);
    }

    @Test
    void getMutualizedCodeListCodes_returnsTheLightViewOfAMutualizedList() {
        MutualizedCodeListCodes codes = new MutualizedCodeListCodes(
                "fr.insee",
                "cl-1",
                "3",
                "Activités",
                List.of(new MutualizedCodeListCodes.Entry("c-1", "01", "Agriculture")));
        when(ddiService.getMutualizedCodeListCodes("fr.insee", "cl-1")).thenReturn(codes);

        ResponseEntity<MutualizedCodeListCodes> result = ddiResources.getMutualizedCodeListCodes("fr.insee", "cl-1");

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(codes, result.getBody());
    }

    @Test
    void getMutualizedCodeListCodes_isNotFoundForAListThatIsNotMutualized() {
        when(ddiService.getMutualizedCodeListCodes("fr.insee", "group-list")).thenReturn(null);

        ResponseEntity<MutualizedCodeListCodes> result =
                ddiResources.getMutualizedCodeListCodes("fr.insee", "group-list");

        assertEquals(HttpStatus.NOT_FOUND, result.getStatusCode());
    }

    @Test
    void getMutualizedCodesLists_withoutCacheControl_doesNotEvictCache() {
        when(ddiService.getMutualizedCodesLists())
                .thenReturn(List.of(new PartialCodesList("cl-1", "ma cl", new Date(), "fr.insee")));

        ResponseEntity<List<CodeListSummaryResponse>> response = ddiResources.getMutualizedCodesLists(null);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        List<CodeListSummaryResponse> body = assertBodyOfSize(response, 1);
        assertEquals("cl-1", body.get(0).id());

        verify(ddiService, never()).evictMutualizedCodesListsCache();
        verify(ddiService).getMutualizedCodesLists();
    }

    @Test
    void getMutualizedCodesLists_exposesTechnicalNameAlongsideLabel() {
        when(ddiService.getMutualizedCodesLists())
                .thenReturn(List.of(
                        new PartialCodesList("cl-1", "Libellé lisible", new Date(), "fr.insee", "CL_NOM_TECHNIQUE")));

        ResponseEntity<List<CodeListSummaryResponse>> response = ddiResources.getMutualizedCodesLists(null);

        List<CodeListSummaryResponse> body = assertBodyOfSize(response, 1);
        assertEquals("Libellé lisible", body.get(0).label());
        assertEquals("CL_NOM_TECHNIQUE", body.get(0).name());
    }

    @Test
    void getMutualizedCodesLists_exposesVersionDate() {
        Date versionDate = new Date(1_750_000_000_000L);
        when(ddiService.getMutualizedCodesLists())
                .thenReturn(List.of(new PartialCodesList("cl-1", "ma cl", versionDate, "fr.insee", "CL_NOM")));

        ResponseEntity<List<CodeListSummaryResponse>> response = ddiResources.getMutualizedCodesLists(null);

        List<CodeListSummaryResponse> body = assertBodyOfSize(response, 1);
        assertEquals(versionDate, body.get(0).versionDate());
    }

    @Test
    void getMutualizedCodesLists_withCacheControlNoCache_evictsCacheThenServesFreshList() {
        when(ddiService.getMutualizedCodesLists())
                .thenReturn(List.of(new PartialCodesList("cl-1", "ma cl", new Date(), "fr.insee")));

        ResponseEntity<List<CodeListSummaryResponse>> response = ddiResources.getMutualizedCodesLists("no-cache");

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertBodyOfSize(response, 1);

        // The cache must be cleared *before* the list is (re)computed, otherwise the stale entry is served.
        InOrder inOrder = inOrder(ddiService);
        inOrder.verify(ddiService).evictMutualizedCodesListsCache();
        inOrder.verify(ddiService).getMutualizedCodesLists();
    }

    @Test
    void getMutualizedCodesLists_withCacheControlNoCacheIgnoringCase_evictsCache() {
        when(ddiService.getMutualizedCodesLists()).thenReturn(List.of());

        ddiResources.getMutualizedCodesLists("No-Cache, no-store");

        verify(ddiService).evictMutualizedCodesListsCache();
    }

    @Test
    void evictCaches_evictsEveryColecticaCacheAndAnswersNoContent() {
        ResponseEntity<Void> response = ddiResources.evictCaches();

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        verify(ddiService).evictAllCaches();
    }

    static Stream<Named<UpdatePhysicalInstanceRequest>> updatePhysicalInstanceRequests() {
        return Stream.of(
                Named.of(
                        "all labels",
                        new UpdatePhysicalInstanceRequest(
                                "Updated Physical Instance Label",
                                "Updated DataRelationship Label",
                                "Updated LogicalRecord Label")),
                Named.of("partial data", new UpdatePhysicalInstanceRequest("Updated Label Only", null, null)));
    }

    @ParameterizedTest
    @MethodSource("updatePhysicalInstanceRequests")
    void shouldUpdatePhysicalInstance(UpdatePhysicalInstanceRequest request) {
        // Given
        String agencyId = "fr.insee";
        String instanceId = "test-id";
        Ddi4Response expectedResponse = createMockDdi4Response();
        when(ddiService.updatePhysicalInstance(agencyId, instanceId, request)).thenReturn(expectedResponse);

        // When
        ResponseEntity<Ddi4Response> result = ddiResources.updatePhysicalInstance(
                agencyId,
                instanceId,
                new PhysicalInstanceUpdateRequest(
                        request.physicalInstanceLabel(),
                        request.dataRelationshipLabel(),
                        request.logicalRecordLabel(),
                        null,
                        null,
                        null,
                        null,
                        request.physicalInstanceDescription()));

        // Then
        assertOkDdi4Json(result);

        verify(ddiService).updatePhysicalInstance(agencyId, instanceId, request);
    }

    @Test
    void shouldReplacePhysicalInstanceWithoutReturningIt() {
        // Given
        String agencyId = "fr.insee";
        String instanceId = "test-id";
        Ddi4Response request = createMockDdi4Response(); // Use full Ddi4Response for PUT

        // When
        var result = ddiResources.replacePhysicalInstance(agencyId, instanceId, request);

        // Then : 204 sans corps — le front relit la PI par le GET, seule source de vérité
        assertEquals(HttpStatus.NO_CONTENT, result.getStatusCode());
        assertNull(result.getBody());

        verify(ddiService).updateFullPhysicalInstance(agencyId, instanceId, request);
    }

    @Test
    void shouldDuplicatePhysicalInstance() {
        PhysicalInstanceDuplicationRequest request = new PhysicalInstanceDuplicationRequest(
                "PI (copy)", "DR", "LR", "su-1", "fr.insee", "group-1", "fr.insee");
        Ddi4Response copy = createMockDdi4Response();
        when(ddiService.duplicatePhysicalInstance(
                        "fr.insee",
                        "pi-src",
                        new DuplicatePhysicalInstanceRequest(
                                "PI (copy)", "DR", "LR", "su-1", "fr.insee", "group-1", "fr.insee")))
                .thenReturn(copy);

        ResponseEntity<Ddi4Response> result = ddiResources.duplicatePhysicalInstance("fr.insee", "pi-src", request);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(MediaType.APPLICATION_JSON, result.getHeaders().getContentType());
        assertEquals(copy, result.getBody());
    }

    @Test
    void shouldCreatePhysicalInstanceReusingSourceVariables() {
        PhysicalInstanceReuseVariablesRequest request = new PhysicalInstanceReuseVariablesRequest(
                "New PI", "DR", "LR", "group-1", "fr.insee", List.of("VAR_1", "VAR_2"));
        Ddi4Response created = createMockDdi4Response();
        when(ddiService.reuseVariables(
                        "fr.insee",
                        "pi-src",
                        new ReuseVariablesRequest(
                                "New PI", "DR", "LR", "group-1", "fr.insee", List.of("VAR_1", "VAR_2"))))
                .thenReturn(created);

        ResponseEntity<Ddi4Response> result = ddiResources.reuseVariables("fr.insee", "pi-src", request);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(MediaType.APPLICATION_JSON, result.getHeaders().getContentType());
        assertEquals(created, result.getBody());
    }

    @Test
    void should_roll_physical_instance_over() {
        PhysicalInstanceRolloverRequest request = new PhysicalInstanceRolloverRequest(
                "PI 2025",
                "DR",
                "LR",
                "su-2025",
                "fr.insee",
                "group-1",
                "fr.insee",
                List.of(
                        new PhysicalInstanceRolloverRequest.Variable("VAR_1", null, null),
                        new PhysicalInstanceRolloverRequest.Variable("VAR_2", "fr.insee", "VAR_2_2025")));
        Ddi4Response created = createMockDdi4Response();
        when(ddiService.rollover(
                        "fr.insee",
                        "pi-src",
                        new RolloverRequest(
                                "PI 2025",
                                "DR",
                                "LR",
                                "su-2025",
                                "fr.insee",
                                "group-1",
                                "fr.insee",
                                List.of(
                                        RolloverVariable.copy("VAR_1"),
                                        RolloverVariable.reuse("VAR_2", "fr.insee", "VAR_2_2025")))))
                .thenReturn(created);

        ResponseEntity<Ddi4Response> result = ddiResources.rollover("fr.insee", "pi-src", request);

        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(MediaType.APPLICATION_JSON, result.getHeaders().getContentType());
        assertEquals(created, result.getBody());
    }

    @Test
    void shouldCreatePhysicalInstance() {
        // Given
        CreatePhysicalInstanceRequest request = new CreatePhysicalInstanceRequest(
                "New Physical Instance Label",
                "New DataRelationship Label",
                "New LogicalRecord Label",
                null,
                null,
                null,
                null);
        Ddi4Response expectedResponse = createMockDdi4Response();
        when(ddiService.createPhysicalInstance(request)).thenReturn(expectedResponse);

        // When
        ResponseEntity<Ddi4Response> result = ddiResources.createPhysicalInstance(new PhysicalInstanceCreationRequest(
                request.physicalInstanceLabel(),
                request.dataRelationshipLabel(),
                request.logicalRecordLabel(),
                request.studyUnitId(),
                request.studyUnitAgency(),
                request.groupId(),
                request.groupAgency(),
                request.physicalInstanceDescription()));

        // Then
        Ddi4Response responseBody = assertOkDdi4Json(result);
        assertNotNull(responseBody.physicalInstance());
        assertEquals(1, responseBody.physicalInstance().size());

        verify(ddiService).createPhysicalInstance(request);
    }

    @Test
    void shouldConvertDdi4ToDdi3() {
        // Given
        Ddi4Response ddi4Request = createMockDdi4Response();
        String expectedXml = """
            <?xml version="1.0" encoding="utf-8"?>
            <ddi:FragmentInstance xmlns:r="ddi:reusable:3_3" xmlns:ddi="ddi:instance:3_3">
              <ddi:TopLevelReference>
                <r:Agency>fr.insee</r:Agency>
                <r:ID>test-id</r:ID>
                <r:Version>1</r:Version>
                <r:TypeOfObject>PhysicalInstance</r:TypeOfObject>
              </ddi:TopLevelReference>
              <ddi:Fragment xmlns:r="ddi:reusable:3_3">
                <PhysicalInstance xmlns="ddi:physicalinstance:3_3" isUniversallyUnique="true" versionDate="2024-06-03T14:29:23.4049817Z">
                  <r:URN>urn:ddi:fr.insee:9a7f1abd-10ec-48f3-975f-fcfedb7dc4cd:1</r:URN>
                  <r:Agency>fr.insee</r:Agency>
                  <r:ID>test-id</r:ID>
                  <r:Version>1</r:Version>
                </PhysicalInstance>
              </ddi:Fragment>
            </ddi:FragmentInstance>
            """;
        when(ddi4toDdi3ConverterService.convertDdi4ToDdi3Xml(ddi4Request)).thenReturn(expectedXml);

        // When
        ResponseEntity<String> result = ddiResources.convertDdi4ToDdi3(ddi4Request);

        // Then
        String responseBody = assertOkXmlBody(result);

        // Verify XML structure
        assertTrue(responseBody.contains("<?xml version=\"1.0\" encoding=\"utf-8\"?>"));
        assertTrue(responseBody.contains("<ddi:FragmentInstance"));
        assertTrue(responseBody.contains("<ddi:TopLevelReference>"));
        assertTrue(responseBody.contains("<r:Agency>fr.insee</r:Agency>"));
        assertTrue(responseBody.contains("<r:ID>test-id</r:ID>"));
        assertTrue(responseBody.contains("<r:TypeOfObject>PhysicalInstance</r:TypeOfObject>"));
        assertTrue(responseBody.contains("<ddi:Fragment"));
        assertTrue(responseBody.contains("</ddi:FragmentInstance>"));

        verify(ddi4toDdi3ConverterService).convertDdi4ToDdi3Xml(ddi4Request);
    }

    @Test
    void shouldConvertDdi3ToDdi4() {
        // Given
        Ddi3Response ddi3Request = createMockDdi3Response();
        Ddi4Response expectedDdi4Response = createMockDdi4Response();
        when(ddi3toDdi4ConverterService.convertDdi3ToDdi4(eq(ddi3Request), anyString()))
                .thenReturn(expectedDdi4Response);

        // When
        ResponseEntity<Ddi4Response> result = ddiResources.convertDdi3ToDdi4(asConversionRequest(ddi3Request));

        // Then
        Ddi4Response responseBody = assertOkDdi4Json(result);
        assertNotNull(responseBody.physicalInstance());
        assertEquals(1, responseBody.physicalInstance().size());

        Ddi4PhysicalInstance physicalInstance = responseBody.physicalInstance().get(0);
        assertEquals("9a7f1abd-10ec-48f3-975f-fcfedb7dc4cd", physicalInstance.id());
        assertEquals("fr.insee", physicalInstance.agency());

        verify(ddi3toDdi4ConverterService).convertDdi3ToDdi4(eq(ddi3Request), anyString());
    }

    @Test
    void shouldConvertEmptyDdi4ToDdi3() {
        // Given
        Ddi4Response emptyDdi4 = new Ddi4Response("file:/jsonSchema.json", null, null, null, null, null, null, null);
        String emptyXml =
                "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<ddi:FragmentInstance xmlns:r=\"ddi:reusable:3_3\" xmlns:ddi=\"ddi:instance:3_3\"/>";
        when(ddi4toDdi3ConverterService.convertDdi4ToDdi3Xml(emptyDdi4)).thenReturn(emptyXml);

        // When
        ResponseEntity<String> result = ddiResources.convertDdi4ToDdi3(emptyDdi4);

        // Then
        String responseBody = assertOkXmlBody(result);
        assertTrue(responseBody.contains("<ddi:FragmentInstance"));

        verify(ddi4toDdi3ConverterService).convertDdi4ToDdi3Xml(emptyDdi4);
    }

    @Test
    void shouldConvertEmptyDdi3ToDdi4() {
        // Given
        Ddi3Response emptyDdi3 =
                new Ddi3Response(new Ddi3Response.Ddi3Options(List.of("RegisterOrReplace")), List.of());
        Ddi4Response emptyDdi4 = new Ddi4Response("file:/jsonSchema.json", null, null, null, null, null, null, null);
        when(ddi3toDdi4ConverterService.convertDdi3ToDdi4(eq(emptyDdi3), anyString()))
                .thenReturn(emptyDdi4);

        // When
        ResponseEntity<Ddi4Response> result = ddiResources.convertDdi3ToDdi4(asConversionRequest(emptyDdi3));

        // Then
        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());

        Ddi4Response responseBody = result.getBody();
        assertNotNull(responseBody);
        assertEquals("file:/jsonSchema.json", responseBody.schema());

        verify(ddi3toDdi4ConverterService).convertDdi3ToDdi4(eq(emptyDdi3), anyString());
    }

    @Test
    void getItemXmlByVersion_shouldReturn200WithXml_whenItemExists() {
        String agency = "fr.insee";
        String id = "c05c0443-fc56-4069-9bea-a9c7300ae0a0";
        String version = "1";
        String xml = "<Fragment><PhysicalInstance/></Fragment>";
        when(ddiService.getItemXml(agency, id, version)).thenReturn(xml);

        ResponseEntity<String> response = ddiResources.getItemXmlByVersion(agency, id, version);

        assertOkWith(response, MediaType.APPLICATION_XML, xml);
        verify(ddiService).getItemXml(agency, id, version);
    }

    @Test
    void getItemXmlByVersion_shouldReturn404_whenItemNotFound() {
        when(ddiService.getItemXml("fr.insee", "unknown-id", "1")).thenReturn(null);

        assertNotFound(() -> ddiResources.getItemXmlByVersion("fr.insee", "unknown-id", "1"));
    }

    @Test
    void getItemJsonByVersion_shouldReturn200WithJson_whenItemExists() {
        String agency = "fr.insee";
        String id = "c05c0443-fc56-4069-9bea-a9c7300ae0a0";
        String version = "1";
        String xml = "<Fragment><PhysicalInstance/></Fragment>";
        ObjectNode expectedJson = new ObjectMapper().createObjectNode().put("ID", id);
        when(ddiService.getItemXml(agency, id, version)).thenReturn(xml);
        when(ddiItemConvertService.convert(xml)).thenReturn(expectedJson);

        ResponseEntity<String> response = ddiResources.getItemJsonByVersion(agency, id, version);

        assertOkWith(response, MediaType.APPLICATION_JSON, expectedJson.toString());
        verify(ddiItemConvertService).convert(xml);
    }

    @Test
    void getItemJsonByVersion_shouldReturn404_whenItemNotFound() {
        when(ddiService.getItemXml("fr.insee", "unknown-id", "1")).thenReturn(null);

        assertNotFound(() -> ddiResources.getItemJsonByVersion("fr.insee", "unknown-id", "1"));
    }

    @Test
    void getItemXml_shouldReturn200WithXml_whenItemExists() {
        String agency = "fr.insee";
        String id = "c05c0443-fc56-4069-9bea-a9c7300ae0a0";
        String xml = "<Fragment><PhysicalInstance/></Fragment>";
        when(ddiService.getItemXml(agency, id)).thenReturn(xml);

        ResponseEntity<String> response = ddiResources.getItemXml(agency, id);

        assertOkWith(response, MediaType.APPLICATION_XML, xml);
        verify(ddiService).getItemXml(agency, id);
    }

    @Test
    void getItemXml_shouldReturn404_whenItemNotFound() {
        when(ddiService.getItemXml("fr.insee", "unknown-id")).thenReturn(null);

        assertNotFound(() -> ddiResources.getItemXml("fr.insee", "unknown-id"));
    }

    @Test
    void getItemJson_shouldReturn200WithJson_whenItemExists() {
        String agency = "fr.insee";
        String id = "c05c0443-fc56-4069-9bea-a9c7300ae0a0";
        String xml = "<Fragment><PhysicalInstance/></Fragment>";
        ObjectNode expectedJson = new ObjectMapper().createObjectNode().put("ID", id);
        when(ddiService.getItemXml(agency, id)).thenReturn(xml);
        when(ddiItemConvertService.convert(xml)).thenReturn(expectedJson);

        ResponseEntity<String> response = ddiResources.getItemJson(agency, id);

        assertOkWith(response, MediaType.APPLICATION_JSON, expectedJson.toString());
        verify(ddiItemConvertService).convert(xml);
    }

    @Test
    void getItemJson_shouldReturn404_whenItemNotFound() {
        when(ddiService.getItemXml("fr.insee", "unknown-id")).thenReturn(null);

        assertNotFound(() -> ddiResources.getItemJson("fr.insee", "unknown-id"));
    }

    @Test
    void shouldGetPhysicalInstancesFilteredByStamp() throws Exception, MissingUserInformationException {
        List<PartialPhysicalInstance> filteredInstances =
                List.of(new PartialPhysicalInstance("pi-1", "Physical Instance 1", new Date(), "fr.insee"));
        givenStampUserReadingPhysicalInstances(userService);
        when(ddiService.getPhysicalInstancesFilteredByStamp(Set.of("stamp-A"))).thenReturn(filteredInstances);

        ResponseEntity<List<PartialPhysicalInstanceResponse>> response = ddiResources.getPhysicalInstances(null);

        List<PartialPhysicalInstanceResponse> result = assertOkListOfSize(response, 1);
        assertEquals("pi-1", result.getFirst().getId());

        verify(ddiService).getPhysicalInstancesFilteredByStamp(Set.of("stamp-A"));
        verify(ddiService, never()).getPhysicalInstances();
    }

    @Test
    void getPhysicalInstances_returnsFullList_forAnInseeUserWhoseRoleIsStamp()
            throws Exception, MissingUserInformationException {
        User inseeManager = new User("user-1", List.of("Gestionnaire_variables_RMESGNCS"), Set.of("stamp-A"), "insee");
        when(userService.findUser(any())).thenReturn(Optional.of(inseeManager));
        // La source de l'utilisateur est transmise : INSEE donne READ ALL (addInseeReadPrivileges).
        when(userService.computeStrategy(inseeManager, RBAC.Module.DDI_PHYSICALINSTANCE, RBAC.Privilege.READ))
                .thenReturn(RBAC.Strategy.ALL);
        when(ddiService.getPhysicalInstances())
                .thenReturn(List.of(new PartialPhysicalInstance("pi-1", "PI 1", new Date(), "fr.insee")));

        ResponseEntity<List<PartialPhysicalInstanceResponse>> response = ddiResources.getPhysicalInstances(null);

        assertEquals(1, response.getBody().size());
        verify(ddiService, never()).getPhysicalInstancesFilteredByStamp(any());
    }

    @Test
    void getPhysicalInstances_returnsEmptyList_whenReadStrategyIsNone()
            throws Exception, MissingUserInformationException {
        User userWithoutDdiRole = new User("user-1", List.of("Utilisateur_RMESGNCS"), Set.of("stamp-A"));
        when(userService.findUser(any())).thenReturn(Optional.of(userWithoutDdiRole));
        givenReadStrategy(RBAC.Strategy.NONE);

        ResponseEntity<List<PartialPhysicalInstanceResponse>> response = ddiResources.getPhysicalInstances(null);

        assertEquals(List.of(), response.getBody());
        verify(ddiService, never()).getPhysicalInstances();
    }

    @Test
    void getPhysicalInstances_returnsEmptyList_whenUserCannotBeResolved()
            throws Exception, MissingUserInformationException {
        when(userService.findUser(any())).thenThrow(new MissingUserInformationException("no user"));

        ResponseEntity<List<PartialPhysicalInstanceResponse>> response = ddiResources.getPhysicalInstances(null);

        assertEquals(List.of(), response.getBody());
        verify(ddiService, never()).getPhysicalInstances();
    }

    @Test
    void searchPhysicalInstances_returnsEmptyList_whenReadStrategyIsNone()
            throws Exception, MissingUserInformationException {
        User userWithoutDdiRole = new User("user-1", List.of("Utilisateur_RMESGNCS"), Set.of("stamp-A"));
        when(userService.findUser(any())).thenReturn(Optional.of(userWithoutDdiRole));
        givenReadStrategy(RBAC.Strategy.NONE);

        ResponseEntity<List<PhysicalInstanceSearchResponse>> response =
                ddiResources.searchPhysicalInstances(null, null);

        assertEquals(List.of(), response.getBody());
        verify(ddiService, never()).searchPhysicalInstances();
    }

    @Test
    void searchPhysicalInstances_mapsRowsWithResolvedParentLabels() {
        givenReadStrategy(RBAC.Strategy.ALL);
        PhysicalInstanceSearchRow row = new PhysicalInstanceSearchRow(
                "fr.insee",
                "pi-1",
                "Instance A",
                new Date(),
                "fr.insee",
                "su-1",
                "Study One",
                "fr.insee",
                "g1",
                "Group One",
                List.of("SO"),
                List.of("G1", "GRP"));
        when(ddiService.searchPhysicalInstances()).thenReturn(List.of(row));

        ResponseEntity<List<PhysicalInstanceSearchResponse>> response =
                ddiResources.searchPhysicalInstances(null, null);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(MediaType.APPLICATION_JSON, response.getHeaders().getContentType());
        List<PhysicalInstanceSearchResponse> body = assertBodyOfSize(response, 1);
        assertEquals("pi-1", body.getFirst().id());
        assertEquals("Instance A", body.getFirst().label());
        assertEquals("Study One", body.getFirst().studyUnitLabel());
        assertEquals("Group One", body.getFirst().groupLabel());
        assertEquals(List.of("SO"), body.getFirst().studyUnitAlternateTitles());
        assertEquals(List.of("G1", "GRP"), body.getFirst().groupAlternateTitles());
        verify(ddiService).searchPhysicalInstances();
    }

    @Test
    void search_physical_instances_exposes_the_description_of_each_row() {
        givenReadStrategy(RBAC.Strategy.ALL);
        PhysicalInstanceSearchRow row = new PhysicalInstanceSearchRow(
                "fr.insee",
                "pi-1",
                "20260930",
                new Date(),
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                List.of(),
                "Fichier de septembre");
        when(ddiService.searchPhysicalInstances()).thenReturn(List.of(row));

        ResponseEntity<List<PhysicalInstanceSearchResponse>> response =
                ddiResources.searchPhysicalInstances(null, null);

        assertEquals(
                "Fichier de septembre", assertBodyOfSize(response, 1).getFirst().description());
    }

    @Test
    void searchPhysicalInstances_withCacheControlNoCache_evictsCacheThenServesFreshRows() {
        givenReadStrategy(RBAC.Strategy.ALL);
        PhysicalInstanceSearchRow row = new PhysicalInstanceSearchRow(
                "fr.insee",
                "pi-1",
                "Instance A",
                new Date(),
                "fr.insee",
                "su-1",
                "Study One",
                "fr.insee",
                "g1",
                "Group One",
                List.of(),
                List.of());
        when(ddiService.searchPhysicalInstances()).thenReturn(List.of(row));

        ResponseEntity<List<PhysicalInstanceSearchResponse>> response =
                ddiResources.searchPhysicalInstances("no-cache", null);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());

        // The cache must be cleared *before* the rows are (re)computed, otherwise the stale entry is served.
        InOrder inOrder = inOrder(ddiService);
        inOrder.verify(ddiService).evictPhysicalInstanceSearchRowsCache();
        inOrder.verify(ddiService).searchPhysicalInstances();
    }

    @Test
    void searchPhysicalInstances_withCacheControlNoStoreIgnoringCase_evictsCache() {
        givenReadStrategy(RBAC.Strategy.ALL);
        when(ddiService.searchPhysicalInstances()).thenReturn(List.of());

        ddiResources.searchPhysicalInstances("No-Store", null);

        verify(ddiService).evictPhysicalInstanceSearchRowsCache();
    }

    @Test
    void searchPhysicalInstances_withoutCacheControl_keepsTheCache() {
        givenReadStrategy(RBAC.Strategy.ALL);
        when(ddiService.searchPhysicalInstances()).thenReturn(List.of());

        ddiResources.searchPhysicalInstances(null, null);

        verify(ddiService, never()).evictPhysicalInstanceSearchRowsCache();
    }

    @Test
    void searchPhysicalInstances_appliesStampStrategy() throws MissingUserInformationException, RmesException {
        PhysicalInstanceSearchRow row = searchRow();
        givenStampUserReadingPhysicalInstances(userService);
        when(ddiService.searchPhysicalInstancesFilteredByStamp(Set.of("stamp-A")))
                .thenReturn(List.of(row));

        ResponseEntity<List<PhysicalInstanceSearchResponse>> response =
                ddiResources.searchPhysicalInstances(null, null);

        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        verify(ddiService).searchPhysicalInstancesFilteredByStamp(Set.of("stamp-A"));
        verify(ddiService, never()).searchPhysicalInstances();
    }

    @Test
    void getPhysicalInstanceParents_serializesStampsField() {
        when(ddiService.getPhysicalInstanceParents("fr.insee", "pi-1"))
                .thenReturn(new PhysicalInstanceParents(
                        "fr.insee",
                        "su-1",
                        "Mon étude",
                        "fr.insee",
                        "grp-1",
                        "Mon groupe",
                        List.of("stamp-A", "stamp-B")));

        ResponseEntity<PhysicalInstanceParentsResponse> response =
                ddiResources.getPhysicalInstanceParents("fr.insee", "pi-1");

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        PhysicalInstanceParentsResponse body = response.getBody();
        assertNotNull(body);
        assertEquals(List.of("stamp-A", "stamp-B"), body.stamps());
        assertEquals("Mon groupe", body.group().label());

        JsonNode json = new ObjectMapper().valueToTree(body);
        assertTrue(json.has("stamps"));
        assertEquals("stamp-A", json.get("stamps").get(0).asText());
        assertEquals("stamp-B", json.get("stamps").get(1).asText());
        assertEquals("Mon groupe", json.get("group").get("label").asText());
    }

    private Ddi4Response createMockDdi4Response() {
        List<LangString> title = LangStrings.of("fr-FR", "Fichier thl-CASD");
        Citation citation = new Citation(title);

        Reference dataRelRef =
                Reference.of("fr.insee", "d8283793-e88d-4cc7-a697-2951054e9a3a", "1", "DataRelationship");

        Ddi4PhysicalInstance physicalInstance = new Ddi4PhysicalInstance(
                Ddi4PhysicalInstance.TYPE_NAME,
                CogsDate.ofDateTime("2024-06-03T14:29:23.4049817Z"),
                "urn:ddi:fr.insee:9a7f1abd-10ec-48f3-975f-fcfedb7dc4cd:1",
                "fr.insee",
                "9a7f1abd-10ec-48f3-975f-fcfedb7dc4cd",
                "1",
                null,
                citation,
                List.of(dataRelRef));

        List<LangString> drLabel = LangStrings.of("fr-FR", "Dessin de fichier thl-CASD");

        Ddi4DataRelationship dataRelationship = new Ddi4DataRelationship(
                Ddi4DataRelationship.TYPE_NAME,
                CogsDate.ofDateTime("2024-06-03T14:29:23.4049817Z"),
                "urn:ddi:fr.insee:d8283793-e88d-4cc7-a697-2951054e9a3a:1",
                "fr.insee",
                "d8283793-e88d-4cc7-a697-2951054e9a3a",
                "1",
                null,
                drLabel,
                null);

        Reference topLevelRef =
                Reference.of("fr.insee", "9a7f1abd-10ec-48f3-975f-fcfedb7dc4cd", "1", "PhysicalInstance");

        return new Ddi4Response(
                "test-schema",
                List.of(topLevelRef),
                List.of(physicalInstance),
                List.of(dataRelationship),
                List.of(),
                List.of(),
                List.of(),
                null);
    }

    private static Ddi3ConversionRequest asConversionRequest(Ddi3Response ddi3) {
        return new Ddi3ConversionRequest(
                ddi3.options(),
                ddi3.items().stream()
                        .map(item -> new Ddi3ConversionRequest.Item(
                                item.itemType(),
                                item.agencyId(),
                                item.version(),
                                item.identifier(),
                                item.item(),
                                item.versionDate(),
                                item.versionResponsibility(),
                                item.isPublished(),
                                item.isDeprecated(),
                                item.isProvisional(),
                                item.itemFormat()))
                        .toList());
    }

    private Ddi3Response createMockDdi3Response() {
        String xmlFragment = """
            <?xml version="1.0" encoding="UTF-8"?>
            <Fragment xmlns="ddi:instance:3_3" xmlns:r="ddi:reusable:3_3">
                <PhysicalInstance xmlns="ddi:physicalinstance:3_3"
                    isUniversallyUnique="true"
                    versionDate="2024-06-03T14:29:23.4049817Z">
                    <r:URN>urn:ddi:fr.insee:9a7f1abd-10ec-48f3-975f-fcfedb7dc4cd:1</r:URN>
                    <r:Agency>fr.insee</r:Agency>
                    <r:ID>test-id</r:ID>
                    <r:Version>1</r:Version>
                    <r:Citation>
                        <r:Title>
                            <r:String xml:lang="fr-FR">Fichier thl-CASD</r:String>
                        </r:Title>
                    </r:Citation>
                </PhysicalInstance>
            </Fragment>
            """;

        Ddi3Response.Ddi3Item item = new Ddi3Response.Ddi3Item(
                "a51e85bb-6259-4488-8df2-f08cb43485f8",
                "fr.insee",
                "1",
                "test-id",
                xmlFragment,
                "2024-06-03T14:29:23.4049817Z",
                "abcde",
                false,
                false,
                false,
                "DC337820-AF3A-4C0B-82F9-CF02535CDE83");

        return new Ddi3Response(new Ddi3Response.Ddi3Options(List.of("RegisterOrReplace")), List.of(item));
    }

    // --- #485 : GET /ddi/codelist/{agency}/{id}[/{version}] ---

    private static final String CL_AGENCY = "fr.insee";
    private static final String CL_ID = "fc65a527-a04b-4505-85de-0a181e54dbad";
    private static final String CL_VERSION = "2";

    private static Ddi4Response emptyDdi4() {
        return new Ddi4Response("ddi:4.0", null, null, null, null, null, null, null);
    }

    @Test
    void getCodeListXml_returns200WithXml() {
        String xml = "<ddi:FragmentInstance><Fragment><CodeList/></Fragment></ddi:FragmentInstance>";
        when(ddiService.getCodeListXml(CL_AGENCY, CL_ID, null)).thenReturn(xml);

        ResponseEntity<String> response = ddiResources.getCodeListXml(CL_AGENCY, CL_ID);

        assertOkWith(response, MediaType.APPLICATION_XML, xml);
        verify(ddiService).getCodeListXml(CL_AGENCY, CL_ID, null);
    }

    @Test
    void getCodeListXml_returns404WhenNull() {
        when(ddiService.getCodeListXml(CL_AGENCY, "unknown", null)).thenReturn(null);

        assertNotFound(() -> ddiResources.getCodeListXml(CL_AGENCY, "unknown"));
    }

    @Test
    void getCodeListJson_returns200WithDdi4() {
        Ddi4Response ddi4 = emptyDdi4();
        when(ddiService.getCodeList(CL_AGENCY, CL_ID, null)).thenReturn(ddi4);

        ResponseEntity<Ddi4Response> response = ddiResources.getCodeListJson(CL_AGENCY, CL_ID);

        assertOkWith(response, MediaType.APPLICATION_JSON, ddi4);
        verify(ddiService).getCodeList(CL_AGENCY, CL_ID, null);
    }

    @Test
    void getCodeListJson_returns404WhenNull() {
        when(ddiService.getCodeList(CL_AGENCY, "unknown", null)).thenReturn(null);

        assertNotFound(() -> ddiResources.getCodeListJson(CL_AGENCY, "unknown"));
    }

    @Test
    void getCodeListXmlByVersion_returns200WithXml() {
        String xml = "<ddi:FragmentInstance/>";
        when(ddiService.getCodeListXml(CL_AGENCY, CL_ID, CL_VERSION)).thenReturn(xml);

        ResponseEntity<String> response = ddiResources.getCodeListXmlByVersion(CL_AGENCY, CL_ID, CL_VERSION);

        assertOkWith(response, MediaType.APPLICATION_XML, xml);
        verify(ddiService).getCodeListXml(CL_AGENCY, CL_ID, CL_VERSION);
    }

    @Test
    void getCodeListJsonByVersion_returns200WithDdi4() {
        Ddi4Response ddi4 = emptyDdi4();
        when(ddiService.getCodeList(CL_AGENCY, CL_ID, CL_VERSION)).thenReturn(ddi4);

        ResponseEntity<Ddi4Response> response = ddiResources.getCodeListJsonByVersion(CL_AGENCY, CL_ID, CL_VERSION);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(ddi4, response.getBody());
        verify(ddiService).getCodeList(CL_AGENCY, CL_ID, CL_VERSION);
    }

    // --- GET /ddi/operation/{id}/physical-instances ---

    @Test
    void getOperationPhysicalInstances_listsThePhysicalInstancesOfTheOperation() {
        when(ddiService.getPhysicalInstancesByOperation("s1268"))
                .thenReturn(List.of(new PartialPhysicalInstance("pi-1", "Individus", null, "fr.insee")));

        ResponseEntity<List<PartialPhysicalInstanceResponse>> response =
                ddiResources.getOperationPhysicalInstances("s1268");

        List<PartialPhysicalInstanceResponse> result = assertOkListOfSize(response, 1);
        assertEquals("pi-1", result.getFirst().getId());
        assertEquals("Individus", result.getFirst().getLabel());
    }

    // --- GET /ddi/operation/{id}/study-units ---

    @Test
    void getOperationStudyUnits_givesEachStudyUnitOfTheOperationWithItsGroup() {
        when(ddiService.getStudyUnitsByOperation("s1268"))
                .thenReturn(List.of(new OperationStudyUnit("fr.insee", "su-1", "Alpha", "fr.insee", "grp-1", "Série")));

        ResponseEntity<List<OperationStudyUnitResponse>> response = ddiResources.getOperationStudyUnits("s1268");

        List<OperationStudyUnitResponse> result = assertOkListOfSize(response, 1);
        assertEquals(
                new OperationStudyUnitResponse(
                        new OperationStudyUnitResponse.Ref("fr.insee", "su-1", "Alpha"),
                        new OperationStudyUnitResponse.Ref("fr.insee", "grp-1", "Série")),
                result.getFirst());
    }

    // --- GET /ddi/operation/{id}/fichiers (JSON, public) ---

    @Test
    void getOperationStudyUnitJson_returns200WithDdi4_whenStudyUnitExists() {
        String id = "op1";
        String operationIri = givenOperationIri(id);
        Ddi4StudyUnitResponse expected = aStudyUnitResponse(operationIri);
        when(ddiService.getStudyUnitByOperationIri(operationIri, null)).thenReturn(Optional.of(expected));

        ResponseEntity<Ddi4StudyUnitResponse> response = ddiResources.getOperationStudyUnitJson(id, null);

        assertOkWith(response, MediaType.APPLICATION_JSON, expected);
        verify(ddiItemConvertService, never()).convert(any());
    }

    @Test
    void getOperationStudyUnitJson_returns404_whenStudyUnitNotFound() {
        String id = "unknown";
        String operationIri = givenOperationIri(id);
        when(ddiService.getStudyUnitByOperationIri(operationIri, null)).thenReturn(Optional.empty());

        assertNotFound(() -> ddiResources.getOperationStudyUnitJson(id, null));
    }

    /** #1145 : la sortie JSON porte la StudyUnit et les PhysicalInstances qu'elle référence. */
    @Test
    void getOperationStudyUnitJson_carriesTheStudyUnitAndItsPhysicalInstances() throws Exception {
        String id = "op1";
        String operationIri = givenOperationIri(id);
        when(ddiService.getStudyUnitByOperationIri(operationIri, null))
                .thenReturn(Optional.of(aStudyUnitResponse(operationIri)));

        JsonNode body = new ObjectMapper()
                .valueToTree(ddiResources.getOperationStudyUnitJson(id, null).getBody());

        assertEquals(List.of("StudyUnit", "PhysicalInstance"), body.get("items").findValuesAsText("$type"));
    }

    private static Ddi4StudyUnitResponse aStudyUnitResponse(String operationIri) {
        return new Ddi4StudyUnitResponse(
                Ddi4Response.SCHEMA_ID,
                List.of(Reference.of("fr.insee", "su-1", "1", Ddi4StudyUnit.TYPE_NAME)),
                List.of(new Ddi4StudyUnit(
                        Ddi4StudyUnit.TYPE_NAME,
                        null,
                        "urn:ddi:fr.insee:su-1:1",
                        "fr.insee",
                        "su-1",
                        "1",
                        null,
                        operationIri,
                        null)),
                List.of(new Ddi4PhysicalInstance(
                        Ddi4PhysicalInstance.TYPE_NAME,
                        null,
                        "urn:ddi:fr.insee:pi-1:1",
                        "fr.insee",
                        "pi-1",
                        "1",
                        null,
                        null,
                        null)));
    }

    // --- GET /ddi/operation/{id}/fichiers (XML DDI 3.3, public) ---

    @Test
    void getOperationStudyUnitXml_returns200WithXml_whenStudyUnitExists() {
        String id = "op1";
        String operationIri = givenOperationIri(id);
        String xml = "<Fragment><StudyUnit/></Fragment>";
        when(ddiService.getStudyUnitXmlByOperationIri(operationIri, null)).thenReturn(Optional.of(xml));

        ResponseEntity<String> response = ddiResources.getOperationStudyUnitXml(id, null);

        assertOkWith(response, MediaType.APPLICATION_XML, xml);
        verify(ddiItemConvertService, never()).convert(any());
    }

    @Test
    void getOperationStudyUnitXml_returns404_whenStudyUnitNotFound() {
        String id = "unknown";
        String operationIri = givenOperationIri(id);
        when(ddiService.getStudyUnitXmlByOperationIri(operationIri, null)).thenReturn(Optional.empty());

        assertNotFound(() -> ddiResources.getOperationStudyUnitXml(id, null));
    }

    // #1143 : le endpoint est exposé sous /ddi/public/operation/{id}/fichiers (et plus sous /studyUnit).

    @Test
    void operationStudyUnitEndpointMappedUnderFichiers_json() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(ddiResources).build();
        String id = "op1";
        String operationIri = givenOperationIri(id);
        when(ddiService.getStudyUnitByOperationIri(operationIri, null))
                .thenReturn(Optional.of(aStudyUnitResponse(operationIri)));

        mockMvc.perform(get("/ddi/public/operation/{id}/fichiers", id).accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    void operationStudyUnitEndpointMappedUnderFichiers_xml() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(ddiResources).build();
        String id = "op1";
        String operationIri = givenOperationIri(id);
        String xml = "<Fragment><StudyUnit/></Fragment>";
        when(ddiService.getStudyUnitXmlByOperationIri(operationIri, null)).thenReturn(Optional.of(xml));

        mockMvc.perform(get("/ddi/public/operation/{id}/fichiers", id).accept(MediaType.APPLICATION_XML))
                .andExpect(status().isOk());
    }

    // #1176 : ?dateMiseAJour=AAAA-MM-JJ ne garde que les PhysicalInstances modifiées depuis cette date.

    @Test
    void operationFichiers_passesTheUpdateDateToTheService_json() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(ddiResources).build();
        String id = "op1";
        String operationIri = givenOperationIri(id);
        when(ddiService.getStudyUnitByOperationIri(operationIri, LocalDate.of(2026, 4, 1)))
                .thenReturn(Optional.of(aStudyUnitResponse(operationIri)));

        mockMvc.perform(get("/ddi/public/operation/{id}/fichiers", id)
                        .param("dateMiseAJour", "2026-04-01")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());
    }

    @Test
    void operationFichiers_passesTheUpdateDateToTheService_xml() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(ddiResources).build();
        String id = "op1";
        String operationIri = givenOperationIri(id);
        when(ddiService.getStudyUnitXmlByOperationIri(operationIri, LocalDate.of(2026, 4, 1)))
                .thenReturn(Optional.of("<Fragment><StudyUnit/></Fragment>"));

        mockMvc.perform(get("/ddi/public/operation/{id}/fichiers", id)
                        .param("dateMiseAJour", "2026-04-01")
                        .accept(MediaType.APPLICATION_XML))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"01/04/2026", "2026-04-01T10:00:00", "2026-13-01", "hier"})
    void operationFichiers_rejectsAMalformedUpdateDateWith400(String dateMiseAJour) throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(ddiResources)
                .setControllerAdvice(new DdiExceptionHandler(), new UnexpectedErrorHandler())
                .build();

        mockMvc.perform(get("/ddi/public/operation/{id}/fichiers", "op1")
                        .param("dateMiseAJour", dateMiseAJour)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for parameter 'dateMiseAJour'"));
        verify(ddiService, never()).getStudyUnitByOperationIri(any(), any());
    }

    @Test
    void oldStudyUnitPathNoLongerMapped() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(ddiResources).build();
        String id = "op1";
        String operationIri = "http://id.insee.fr/operations/operation/op1";
        // Réponse non nulle : si l'ancien path était encore mappé on aurait 200, pas 404.
        lenient()
                .when(bauhausUriBuilder.getCompleteUriPublication("operation", id))
                .thenReturn(operationIri);
        lenient()
                .when(ddiService.getStudyUnitXmlByOperationIri(operationIri, null))
                .thenReturn(Optional.of("<Fragment><StudyUnit/></Fragment>"));

        mockMvc.perform(get("/ddi/public/operation/{id}/studyUnit", id).accept(MediaType.APPLICATION_XML))
                .andExpect(status().isNotFound());
    }

    private String givenOperationIri(String id) {
        String operationIri = "http://id.insee.fr/operations/operation/" + id;
        when(bauhausUriBuilder.getCompleteUriPublication("operation", id)).thenReturn(operationIri);
        return operationIri;
    }

    private static PhysicalInstanceSearchRow searchRow() {
        return new PhysicalInstanceSearchRow(
                "fr.insee",
                "pi-1",
                "Instance A",
                new Date(),
                "fr.insee",
                "su-1",
                "Study One",
                "fr.insee",
                "g1",
                "Group One",
                List.of(),
                List.of());
    }

    /** 200 JSON dont le corps est la réponse DDI 4 de schéma {@code test-schema}, rendue pour la suite. */
    private static Ddi4Response assertOkDdi4Json(ResponseEntity<Ddi4Response> result) {
        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(MediaType.APPLICATION_JSON, result.getHeaders().getContentType());

        Ddi4Response responseBody = result.getBody();
        assertNotNull(responseBody);
        assertEquals("test-schema", responseBody.schema());
        return responseBody;
    }

    /** 200 XML dont le corps est non nul, rendu pour la suite. */
    private static String assertOkXmlBody(ResponseEntity<String> result) {
        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals(MediaType.APPLICATION_XML, result.getHeaders().getContentType());

        String responseBody = result.getBody();
        assertNotNull(responseBody);
        return responseBody;
    }

    private static void assertOkWith(ResponseEntity<?> response, MediaType contentType, Object expectedBody) {
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(contentType, response.getHeaders().getContentType());
        assertEquals(expectedBody, response.getBody());
    }

    /** Un item introuvable lève un 404, que le filet des erreurs sert au format {@code ApiError}. */
    private static void assertNotFound(Executable call) {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class, call);
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }
}
