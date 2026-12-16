package fr.insee.rmes.modules.ddi.physical_instances.domain.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.DdiItemNotFoundException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.DuplicateDdiValueException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.InvalidRolloverException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.InvalidSentinelValuesException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.BasedOnObject;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CategoryCodeListUsage;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Citation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Code;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CodeListVariableUsage;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CodeRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CogsDate;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CreatePhysicalInstanceRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CodeList;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Group;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4GroupResponse;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4ManagedMissingValuesRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4PhysicalInstance;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnitResponse;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Variable;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.DuplicatePhysicalInstanceRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangString;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangStrings;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.MutualizedCodeListCodes;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.OperationStudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialCodeListScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialCodesList;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialGroup;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialLogicalProduct;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialMissingValuesRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialPhysicalInstance;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceParents;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceSearchRow;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.ReuseVariablesRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.RolloverRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.RolloverVariable;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.UpdatePhysicalInstanceRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.UsageItem;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.VariableRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.serverside.DDIRepository;
import fr.insee.rmes.modules.operation.operations.domain.port.serverside.OperationIrisPort;
import fr.insee.rmes.modules.operation.series.domain.port.serverside.SeriesCreatorsPort;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DDIServiceImplTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-08-03T08:00:00Z"), ZoneOffset.ofHours(2));

    @Mock
    private DDIRepository ddiRepository;

    @Mock
    private SeriesCreatorsPort seriesCreatorsPort;

    @Mock
    private OperationIrisPort operationIrisPort;

    private DDIServiceImpl ddiService;

    @BeforeEach
    void setUp() {
        ddiService = new DDIServiceImpl(ddiRepository, seriesCreatorsPort, operationIrisPort, FIXED_CLOCK, Set.of());
    }

    @Test
    void shouldGetPhysicalInstances() {
        // Given
        when(ddiRepository.getPhysicalInstanceSearchRows())
                .thenReturn(List.of(
                        searchRow("pi-1", "Physical Instance 1", "g1"),
                        searchRow("pi-2", "Physical Instance 2", "g1"),
                        searchRow("pi-3", "Physical Instance 3", "g2")));

        // When
        List<PartialPhysicalInstance> result = ddiService.getPhysicalInstances();

        // Then
        assertNotNull(result);
        assertEquals(3, result.size());
        assertEquals("pi-1", result.get(0).id());
        assertEquals("Physical Instance 1", result.get(0).label());
        assertEquals("pi-2", result.get(1).id());
        assertEquals("Physical Instance 2", result.get(1).label());
        assertEquals("pi-3", result.get(2).id());
        assertEquals("Physical Instance 3", result.get(2).label());

        verify(ddiRepository).getPhysicalInstanceSearchRows();
    }

    @Test
    void getPhysicalInstances_exposesTheDescriptionOfEachRow() {
        PhysicalInstanceSearchRow row = searchRow("pi-1", "20260930", "g1");
        when(ddiRepository.getPhysicalInstanceSearchRows())
                .thenReturn(List.of(new PhysicalInstanceSearchRow(
                        row.agency(),
                        row.id(),
                        row.label(),
                        row.versionDate(),
                        row.studyUnitAgency(),
                        row.studyUnitId(),
                        row.studyUnitLabel(),
                        row.groupAgency(),
                        row.groupId(),
                        row.groupLabel(),
                        row.studyUnitAlternateTitles(),
                        row.groupAlternateTitles(),
                        "Fichier de septembre")));

        assertEquals(
                List.of("Fichier de septembre"),
                ddiService.getPhysicalInstances().stream()
                        .map(PartialPhysicalInstance::description)
                        .toList());
    }

    @Test
    void getPhysicalInstances_readsTheSameCachedRowsAsTheStampFilteredList() {
        Date versionDate = new Date();
        when(ddiRepository.getPhysicalInstanceSearchRows())
                .thenReturn(List.of(
                        new PhysicalInstanceSearchRow(
                                "fr.insee",
                                "pi-1",
                                "Attachée",
                                versionDate,
                                "fr.insee",
                                "su-1",
                                "Study",
                                "fr.insee",
                                "g1",
                                "Group",
                                List.of(),
                                List.of()),
                        new PhysicalInstanceSearchRow(
                                "fr.insee",
                                "pi-2",
                                "Orpheline",
                                versionDate,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                List.of(),
                                List.of())));

        List<PartialPhysicalInstance> result = ddiService.getPhysicalInstances();

        assertEquals(
                List.of(
                        new PartialPhysicalInstance("pi-1", "Attachée", versionDate, "fr.insee"),
                        new PartialPhysicalInstance("pi-2", "Orpheline", versionDate, "fr.insee")),
                result);
        verify(ddiRepository, never()).getPhysicalInstancesViaAdvancedQuery();
    }

    @Test
    void getPhysicalInstances_shouldBeSortedByLabelAscending() {
        when(ddiRepository.getPhysicalInstanceSearchRows())
                .thenReturn(List.of(
                        searchRow("pi-c", "Charlie", "g1"),
                        searchRow("pi-a", "alpha", "g1"),
                        searchRow("pi-b", "Bravo", "g1")));

        List<PartialPhysicalInstance> result = ddiService.getPhysicalInstances();

        assertEquals(
                List.of("alpha", "Bravo", "Charlie"),
                result.stream().map(PartialPhysicalInstance::label).toList());
    }

    @Test
    void getPhysicalInstancesFilteredByStamp_shouldBeSortedByLabelAscending() {
        String iri = "http://id.insee.fr/operations/serie/s1";
        when(ddiRepository.getGroups()).thenReturn(List.of(groupWithSeries("g1", iri)));
        when(seriesCreatorsPort.getCreatorsForSeries(Set.of(iri))).thenReturn(Map.of(iri, List.of("stamp-A")));
        when(ddiRepository.getPhysicalInstanceSearchRows())
                .thenReturn(List.of(searchRow("pi-c", "Charlie", "g1"), searchRow("pi-a", "alpha", "g1")));

        List<PartialPhysicalInstance> result = ddiService.getPhysicalInstancesFilteredByStamp(Set.of("stamp-A"));

        assertEquals(
                List.of("alpha", "Charlie"),
                result.stream().map(PartialPhysicalInstance::label).toList());
    }

    @Test
    void searchPhysicalInstances_returnsRepositoryRowsSortedByLabelWithResolvedParentLabels() {
        PhysicalInstanceSearchRow charlie = new PhysicalInstanceSearchRow(
                "fr.insee",
                "pi-c",
                "Charlie",
                new Date(),
                "fr.insee",
                "su-1",
                "Study One",
                "fr.insee",
                "g1",
                "Group One",
                List.of(),
                List.of());
        PhysicalInstanceSearchRow alpha = new PhysicalInstanceSearchRow(
                "fr.insee",
                "pi-a",
                "alpha",
                new Date(),
                "fr.insee",
                "su-1",
                "Study One",
                "fr.insee",
                "g1",
                "Group One",
                List.of(),
                List.of());
        when(ddiRepository.getPhysicalInstanceSearchRows()).thenReturn(List.of(charlie, alpha));

        List<PhysicalInstanceSearchRow> rows = ddiService.searchPhysicalInstances();

        assertEquals(
                List.of("alpha", "Charlie"),
                rows.stream().map(PhysicalInstanceSearchRow::label).toList());
        assertEquals("Study One", rows.get(0).studyUnitLabel());
        assertEquals("Group One", rows.get(0).groupLabel());
    }

    @Test
    void searchPhysicalInstancesFilteredByStamp_keepsRowsWhoseGroupCreatorMatchesAndDropsOrphans() {
        String iri1 = "http://id.insee.fr/operations/serie/s1";
        String iri2 = "http://id.insee.fr/operations/serie/s2";
        when(ddiRepository.getGroups()).thenReturn(List.of(groupWithSeries("g1", iri1), groupWithSeries("g2", iri2)));
        when(seriesCreatorsPort.getCreatorsForSeries(Set.of(iri1, iri2)))
                .thenReturn(Map.of(iri1, List.of("stamp-A"), iri2, List.of("stamp-B")));
        PhysicalInstanceSearchRow orphan = new PhysicalInstanceSearchRow(
                "fr.insee", "pi-3", "Orphan", new Date(), null, null, null, null, null, null, List.of(), List.of());
        when(ddiRepository.getPhysicalInstanceSearchRows())
                .thenReturn(List.of(searchRow("pi-1", "Kept", "g1"), searchRow("pi-2", "Other team", "g2"), orphan));

        List<PhysicalInstanceSearchRow> rows = ddiService.searchPhysicalInstancesFilteredByStamp(Set.of("stamp-A"));

        assertEquals(
                List.of("Kept"),
                rows.stream().map(PhysicalInstanceSearchRow::label).toList());
        verify(ddiRepository, never()).getGroup(anyString(), anyString());
    }

    @Test
    void shouldGetLogicalProducts() {
        // Given
        List<PartialLogicalProduct> expectedProducts = List.of(
                new PartialLogicalProduct("lp-1", "Logical Product 1", new Date(), "fr.insee"),
                new PartialLogicalProduct("lp-2", "Logical Product 2", new Date(), "fr.insee"));
        when(ddiRepository.getLogicalProducts()).thenReturn(expectedProducts);

        // When
        List<PartialLogicalProduct> result = ddiService.getLogicalProducts();

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("lp-1", result.get(0).id());
        assertEquals("Logical Product 1", result.get(0).label());
        assertEquals("lp-2", result.get(1).id());
        assertEquals("Logical Product 2", result.get(1).label());

        verify(ddiRepository).getLogicalProducts();
    }

    @Test
    void shouldGetLogicalProductsByGroup() {
        // Given
        List<PartialLogicalProduct> expectedProducts =
                List.of(new PartialLogicalProduct("lp-1", "Produit Logique 1", new Date(), "fr.insee"));
        when(ddiRepository.getLogicalProductsByGroup("fr.insee", "group-1")).thenReturn(expectedProducts);

        // When
        List<PartialLogicalProduct> result = ddiService.getLogicalProductsByGroup("fr.insee", "group-1");

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("lp-1", result.get(0).id());

        verify(ddiRepository).getLogicalProductsByGroup("fr.insee", "group-1");
    }

    @Test
    void shouldGetCodeListSchemes() {
        // Given
        List<PartialCodeListScheme> expected = List.of(
                new PartialCodeListScheme("cls-1", "Schéma 1", new Date(), "fr.insee"),
                new PartialCodeListScheme("cls-2", "Schéma 2", new Date(), "fr.insee"));
        when(ddiRepository.getCodeListSchemes()).thenReturn(expected);

        // When
        List<PartialCodeListScheme> result = ddiService.getCodeListSchemes();

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("cls-1", result.get(0).id());

        verify(ddiRepository).getCodeListSchemes();
    }

    @Test
    void shouldGetCodeListSchemesByLogicalProduct() {
        // Given
        List<PartialCodeListScheme> expectedSchemes =
                List.of(new PartialCodeListScheme("cls-1", "Schéma 1", new Date(), "fr.insee"));
        when(ddiRepository.getCodeListSchemesByLogicalProduct("fr.insee", "lp-1"))
                .thenReturn(expectedSchemes);

        // When
        List<PartialCodeListScheme> result = ddiService.getCodeListSchemesByLogicalProduct("fr.insee", "lp-1");

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("cls-1", result.get(0).id());

        verify(ddiRepository).getCodeListSchemesByLogicalProduct("fr.insee", "lp-1");
    }

    @Test
    void shouldGetCodeListsByCodeListScheme() {
        // Given
        List<PartialCodesList> expected =
                List.of(new PartialCodesList("code-list-1", "Liste 1", new Date(), "fr.insee"));
        when(ddiRepository.getCodeListsByCodeListScheme("fr.insee", "cls-1")).thenReturn(expected);

        // When
        List<PartialCodesList> result = ddiService.getCodeListsByCodeListScheme("fr.insee", "cls-1");

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("code-list-1", result.get(0).id());

        verify(ddiRepository).getCodeListsByCodeListScheme("fr.insee", "cls-1");
    }

    @Test
    void shouldDelegateGroupCodeListsToTheRepository() {
        List<PartialCodesList> expected = List.of(new PartialCodesList("cl-1", "Liste 1", new Date(), "fr.insee"));
        when(ddiRepository.getCodeListsByGroup("fr.insee", "group-1")).thenReturn(expected);

        assertEquals(expected, ddiService.getCodeListsByGroup("fr.insee", "group-1"));
    }

    /** Valeurs sentinelles (#1566) : le service délègue la liste des MMVR réutilisables au repository. */
    @Test
    void shouldGetMissingValuesRepresentationsByGroup() {
        List<PartialMissingValuesRepresentation> expected = List.of(new PartialMissingValuesRepresentation(
                "mmvr-1", "fr.insee", "1", "Valeurs sentinelles NSP/REF", "cl-sentinelles", List.of("NSP", "REF")));
        when(ddiRepository.getMissingValuesRepresentationsByGroup("fr.insee", "group-1"))
                .thenReturn(expected);

        List<PartialMissingValuesRepresentation> result =
                ddiService.getMissingValuesRepresentationsByGroup("fr.insee", "group-1");

        assertEquals(expected, result);
    }

    @Test
    void shouldGetMissingCodesListsByGroup() {
        // Délégation pure au repository (la marche Group → LP → MRS → MMVR → CodeList y est faite).
        List<PartialCodesList> expected =
                List.of(new PartialCodesList("cl-1", "Sentinelles âge", new Date(), "fr.insee"));
        when(ddiRepository.getMissingCodesListsByGroup("fr.insee", "group-1")).thenReturn(expected);

        List<PartialCodesList> result = ddiService.getMissingCodesListsByGroup("fr.insee", "group-1");

        assertEquals(expected, result);
        verify(ddiRepository).getMissingCodesListsByGroup("fr.insee", "group-1");
    }

    @Test
    void shouldGetVariablesUsingCodeList() {
        // Given
        List<CodeListVariableUsage> expected = List.of(new CodeListVariableUsage(
                "fr.insee",
                "su-1",
                "Recensement 2024",
                "fr.insee",
                "pi-1",
                "Fichier détail",
                "fr.insee",
                "var-1",
                "Sexe"));
        when(ddiRepository.getVariablesUsingCodeList("fr.insee", "cl-1")).thenReturn(expected);

        // When
        List<CodeListVariableUsage> result = ddiService.getVariablesUsingCodeList("fr.insee", "cl-1");

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("var-1", result.get(0).variableId());
        assertEquals("pi-1", result.get(0).physicalInstanceId());

        verify(ddiRepository).getVariablesUsingCodeList("fr.insee", "cl-1");
    }

    @Test
    void shouldGetCodeListsUsingCategory() {
        // Given
        List<CategoryCodeListUsage> expected = List.of(new CategoryCodeListUsage(
                new UsageItem("fr.insee", "grp-1", "Groupe démographie"),
                new UsageItem("fr.insee", "su-1", "Recensement 2024"),
                new UsageItem("fr.insee", "pi-1", "Fichier détail"),
                new UsageItem("fr.insee", "var-1", "Sexe"),
                new UsageItem("fr.insee", "cl-1", "Pays")));
        when(ddiRepository.getCodeListsUsingCategory("fr.insee", "cat-1")).thenReturn(expected);

        // When
        List<CategoryCodeListUsage> result = ddiService.getCodeListsUsingCategory("fr.insee", "cat-1");

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("cl-1", result.get(0).codeList().id());
        assertEquals("Pays", result.get(0).codeList().label());

        verify(ddiRepository).getCodeListsUsingCategory("fr.insee", "cat-1");
    }

    @Test
    void shouldGetDdi4PhysicalInstance() {
        // Given
        String agencyId = "fr.insee";
        String instanceId = "pi-test";
        Ddi4Response expectedResponse =
                new Ddi4Response("test-schema", List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null);
        when(ddiRepository.getPhysicalInstance(agencyId, instanceId)).thenReturn(expectedResponse);

        // When
        Ddi4Response result = ddiService.getDdi4PhysicalInstance(agencyId, instanceId);

        // Then
        assertNotNull(result);
        assertEquals("test-schema", result.schema());

        verify(ddiRepository).getPhysicalInstance(agencyId, instanceId);
    }

    @Test
    void getDdi4PhysicalInstance_sortsVariablesByNameAscending() {
        String agencyId = "fr.insee";
        String instanceId = "pi-1";
        Ddi4Response repoResponse = new Ddi4Response(
                Ddi4Response.SCHEMA_ID,
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        variableWithName("v-c", "charlie"),
                        variableWithName("v-a", "alpha"),
                        variableWithName("v-b", "bravo")),
                List.of(),
                List.of(),
                null);
        when(ddiRepository.getPhysicalInstance(agencyId, instanceId)).thenReturn(repoResponse);

        Ddi4Response result = ddiService.getDdi4PhysicalInstance(agencyId, instanceId);

        assertEquals(
                List.of("alpha", "bravo", "charlie"),
                result.variable().stream()
                        .map(v -> v.variableName().getFirst().value())
                        .toList());
    }

    private Ddi4Variable variableWithName(String id, String name) {
        return new Ddi4Variable(
                Ddi4Variable.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:" + id + ":1",
                "fr.insee",
                id,
                "1",
                null,
                LangStrings.of("fr-FR", name),
                null,
                null,
                null,
                null);
    }

    @Test
    void getPhysicalInstanceCodeLists_delegatesToRepository() {
        // Le endpoint /codeslists doit s'appuyer sur une méthode dédiée du repo
        // au lieu de récupérer la PI complète (qui n'inclut plus les CodeList).
        String agencyId = "fr.insee";
        String instanceId = "pi-test";
        List<Ddi4CodeList> expected = List.of(new Ddi4CodeList(
                Ddi4CodeList.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:cl-1:1",
                agencyId,
                "cl-1",
                "1",
                LangStrings.of("fr-FR", "ma cl"),
                null,
                List.<Code>of()));
        when(ddiRepository.getPhysicalInstanceCodeLists(agencyId, instanceId)).thenReturn(expected);

        List<Ddi4CodeList> result = ddiService.getPhysicalInstanceCodeLists(agencyId, instanceId);

        assertSame(expected, result);
        verify(ddiRepository).getPhysicalInstanceCodeLists(agencyId, instanceId);
    }

    @Test
    void shouldUpdatePhysicalInstance() {
        // Given
        String agencyId = "fr.insee";
        String instanceId = "test-id";
        UpdatePhysicalInstanceRequest request = new UpdatePhysicalInstanceRequest(
                "Updated Physical Instance Label", "Updated DataRelationship Label", "Updated LogicalRecord Label");
        Ddi4Response expectedResponse = new Ddi4Response(
                "updated-schema", List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null);
        when(ddiRepository.getPhysicalInstance(agencyId, instanceId)).thenReturn(expectedResponse);

        // When
        Ddi4Response result = ddiService.updatePhysicalInstance(agencyId, instanceId, request);

        // Then
        assertNotNull(result);
        assertEquals("updated-schema", result.schema());
        verify(ddiRepository).updatePhysicalInstance(agencyId, instanceId, request);
        verify(ddiRepository).getPhysicalInstance(agencyId, instanceId);
    }

    @Test
    void shouldReturnTheCopyAfterDuplicatingPhysicalInstance() {
        DuplicatePhysicalInstanceRequest request = new DuplicatePhysicalInstanceRequest(
                "PI (copy)", null, null, "su-1", "fr.insee", "group-1", "fr.insee");
        when(ddiRepository.duplicatePhysicalInstance("fr.insee", "pi-src", request))
                .thenReturn(Reference.of("fr.insee", "pi-copy", "1", "PhysicalInstance"));
        Ddi4Response copy = new Ddi4Response("copy-schema", null, null, null, null, null, null, null);
        when(ddiRepository.getPhysicalInstance("fr.insee", "pi-copy")).thenReturn(copy);

        Ddi4Response result = ddiService.duplicatePhysicalInstance("fr.insee", "pi-src", request);

        assertEquals(copy, result);
    }

    @Test
    void shouldReturnTheNewInstanceAfterReusingVariables() {
        ReuseVariablesRequest request =
                new ReuseVariablesRequest("New PI", null, null, "group-1", "fr.insee", List.of("VAR_1"));
        when(ddiRepository.reuseVariables("fr.insee", "pi-src", request))
                .thenReturn(Reference.of("fr.insee", "pi-new", "1", "PhysicalInstance"));
        Ddi4Response created = new Ddi4Response("new-schema", null, null, null, null, null, null, null);
        when(ddiRepository.getPhysicalInstance("fr.insee", "pi-new")).thenReturn(created);

        Ddi4Response result = ddiService.reuseVariables("fr.insee", "pi-src", request);

        assertEquals(created, result);
    }

    // --- Nouvelle période (#1672) ------------------------------------------------------------------

    private static final String GROUP = "group-1";
    private static final String TARGET_STUDY_UNIT = "su-2025";

    /** pi-src, rangée sous su-2024 / group-1 qui classe aussi su-2025, utilise VAR_1 et VAR_2. */
    private void stubRolloverSource() {
        when(ddiRepository.getPhysicalInstanceParents("fr.insee", "pi-src"))
                .thenReturn(new PhysicalInstanceParents("fr.insee", "su-2024", "fr.insee", GROUP));
        lenient()
                .when(ddiRepository.findGroup("fr.insee", GROUP))
                .thenReturn(Optional.of(groupClassing("su-2024", TARGET_STUDY_UNIT)));
        lenient().when(ddiRepository.getPhysicalInstance("fr.insee", "pi-src")).thenReturn(rolloverSource());
    }

    private static Ddi4Group groupClassing(String... studyUnitIds) {
        return new Ddi4Group(
                Ddi4Group.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:" + GROUP + ":1",
                "fr.insee",
                GROUP,
                "1",
                null,
                new Citation(LangStrings.of("fr-FR", "Série")),
                Arrays.stream(studyUnitIds)
                        .map(id -> Reference.of("fr.insee", id, "1", "StudyUnit"))
                        .toList(),
                null,
                null,
                null);
    }

    private Ddi4Response rolloverSource() {
        return new Ddi4Response(
                Ddi4Response.SCHEMA_ID,
                List.of(Reference.of("fr.insee", "pi-src", "1", "PhysicalInstance")),
                null,
                null,
                List.of(variableWithName("VAR_1", "SEXE"), variableWithName("VAR_2", "AGE")),
                null,
                null,
                null);
    }

    private static Ddi4Variable derivedVariable(String id, String basedOnId) {
        return new Ddi4Variable(
                Ddi4Variable.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:" + id + ":1",
                "fr.insee",
                id,
                "1",
                BasedOnObject.of(List.of(Reference.of("fr.insee", basedOnId, "1", Ddi4Variable.TYPE_NAME))),
                LangStrings.of("fr-FR", id),
                null,
                null,
                null,
                null);
    }

    private static RolloverRequest rolloverRequest(String studyUnitId, String groupId, RolloverVariable... variables) {
        return new RolloverRequest(
                "PI 2025", null, null, studyUnitId, "fr.insee", groupId, "fr.insee", List.of(variables));
    }

    @Test
    void rollover_createsTheNewPeriodInTheTargetStudyUnitAndReturnsIt() {
        stubRolloverSource();
        when(ddiRepository.getStudyUnitVariables("fr.insee", TARGET_STUDY_UNIT))
                .thenReturn(new Ddi4Response(
                        Ddi4Response.SCHEMA_ID,
                        null,
                        null,
                        null,
                        List.of(derivedVariable("VAR_1_2025", "VAR_1")),
                        null,
                        null,
                        null));
        RolloverRequest request = rolloverRequest(
                TARGET_STUDY_UNIT,
                GROUP,
                RolloverVariable.reuse("VAR_1", "fr.insee", "VAR_1_2025"),
                RolloverVariable.copy("VAR_2"));
        when(ddiRepository.rollover(
                        rolloverSource(),
                        request,
                        Map.of("VAR_1", Reference.of("fr.insee", "VAR_1_2025", "1", Ddi4Variable.TYPE_NAME))))
                .thenReturn(Reference.of("fr.insee", "pi-2025", "1", "PhysicalInstance"));
        Ddi4Response created = new Ddi4Response("created", null, null, null, null, null, null, null);
        when(ddiRepository.getPhysicalInstance("fr.insee", "pi-2025")).thenReturn(created);

        Ddi4Response result = ddiService.rollover("fr.insee", "pi-src", request);

        assertEquals(created, result);
    }

    @Test
    void rollover_withoutReuse_doesNotReadTheTargetStudyUnitVariables() {
        stubRolloverSource();
        RolloverRequest request = rolloverRequest(TARGET_STUDY_UNIT, GROUP, RolloverVariable.copy("VAR_1"));
        when(ddiRepository.rollover(rolloverSource(), request, Map.of()))
                .thenReturn(Reference.of("fr.insee", "pi-2025", "1", "PhysicalInstance"));

        ddiService.rollover("fr.insee", "pi-src", request);

        verify(ddiRepository, never()).getStudyUnitVariables(anyString(), anyString());
    }

    @Test
    void rollover_rejectsAGroupOtherThanTheSourceOne() {
        stubRolloverSource();
        RolloverRequest request = rolloverRequest(TARGET_STUDY_UNIT, "group-2", RolloverVariable.copy("VAR_1"));

        InvalidRolloverException e =
                assertThrows(InvalidRolloverException.class, () -> ddiService.rollover("fr.insee", "pi-src", request));

        assertEquals(InvalidRolloverException.Code.ROLLOVER_GROUP_MISMATCH, e.code());
        verify(ddiRepository, never()).rollover(any(), any(), any());
    }

    @Test
    void rollover_rejectsTheStudyUnitOfTheSource() {
        stubRolloverSource();
        RolloverRequest request = rolloverRequest("su-2024", GROUP, RolloverVariable.copy("VAR_1"));

        InvalidRolloverException e =
                assertThrows(InvalidRolloverException.class, () -> ddiService.rollover("fr.insee", "pi-src", request));

        assertEquals(InvalidRolloverException.Code.ROLLOVER_SAME_STUDY_UNIT, e.code());
        verify(ddiRepository, never()).rollover(any(), any(), any());
    }

    @Test
    void rollover_rejectsAStudyUnitTheGroupDoesNotClassify() {
        stubRolloverSource();
        RolloverRequest request = rolloverRequest("su-other", GROUP, RolloverVariable.copy("VAR_1"));

        InvalidRolloverException e =
                assertThrows(InvalidRolloverException.class, () -> ddiService.rollover("fr.insee", "pi-src", request));

        assertEquals(InvalidRolloverException.Code.ROLLOVER_STUDY_UNIT_NOT_IN_GROUP, e.code());
        verify(ddiRepository, never()).rollover(any(), any(), any());
    }

    @Test
    void rollover_rejectsAVariableTheSourceDoesNotUse() {
        stubRolloverSource();
        RolloverRequest request = rolloverRequest(
                TARGET_STUDY_UNIT, GROUP, RolloverVariable.copy("VAR_1"), RolloverVariable.copy("VAR_UNKNOWN"));

        InvalidRolloverException e =
                assertThrows(InvalidRolloverException.class, () -> ddiService.rollover("fr.insee", "pi-src", request));

        assertEquals(InvalidRolloverException.Code.ROLLOVER_VARIABLES_NOT_IN_SOURCE, e.code());
        assertEquals(Map.of("variables", "VAR_UNKNOWN"), e.params());
        verify(ddiRepository, never()).rollover(any(), any(), any());
    }

    @Test
    void rollover_rejectsReusingAVariableNotDirectlyDerivedFromTheSourceVariable() {
        // VAR_1_2026 dérive de VAR_1_2025, elle-même dérivée de VAR_1 : seule la référence BasedOn
        // directe compte, l'ascendance n'est pas remontée.
        stubRolloverSource();
        when(ddiRepository.getStudyUnitVariables("fr.insee", TARGET_STUDY_UNIT))
                .thenReturn(new Ddi4Response(
                        Ddi4Response.SCHEMA_ID,
                        null,
                        null,
                        null,
                        List.of(derivedVariable("VAR_1_2025", "VAR_1"), derivedVariable("VAR_1_2026", "VAR_1_2025")),
                        null,
                        null,
                        null));
        RolloverRequest request =
                rolloverRequest(TARGET_STUDY_UNIT, GROUP, RolloverVariable.reuse("VAR_1", "fr.insee", "VAR_1_2026"));

        InvalidRolloverException e =
                assertThrows(InvalidRolloverException.class, () -> ddiService.rollover("fr.insee", "pi-src", request));

        assertEquals(InvalidRolloverException.Code.ROLLOVER_INVALID_REUSE, e.code());
        assertEquals(Map.of("variables", "VAR_1"), e.params());
        verify(ddiRepository, never()).rollover(any(), any(), any());
    }

    @Test
    void shouldKeepStoredVersionDateForUnchangedItemsOnFullUpdate() {
        // Given : l'état stocké et un payload au même contenu mais avec une autre date
        CogsDate storedDate = CogsDate.ofDateTime("2020-01-01T00:00:00Z");
        Ddi4Response stored = physicalInstanceOnlyResponse(storedDate, "Ma PI");
        Ddi4Response incoming = physicalInstanceOnlyResponse(CogsDate.ofDateTime("2026-01-01T00:00:00Z"), "Ma PI");
        when(ddiRepository.getStoredItems(any())).thenReturn(stored);

        // When
        ddiService.updateFullPhysicalInstance("fr.insee", "pi-1", incoming);

        // Then : GET préalable, puis update avec le payload réconcilié (date stockée)
        InOrder inOrder = inOrder(ddiRepository);
        inOrder.verify(ddiRepository).getStoredItems(any());
        ArgumentCaptor<Ddi4Response> saved = ArgumentCaptor.forClass(Ddi4Response.class);
        inOrder.verify(ddiRepository).updateFullPhysicalInstance(eq("fr.insee"), eq("pi-1"), saved.capture());
        assertEquals(storedDate, saved.getValue().physicalInstance().getFirst().versionDate());
    }

    @Test
    void shouldStampModifiedItemsWithClockNowOnFullUpdate() {
        // Given : le contenu de la PI change (titre)
        Ddi4Response stored = physicalInstanceOnlyResponse(CogsDate.ofDateTime("2020-01-01T00:00:00Z"), "Ma PI");
        Ddi4Response incoming =
                physicalInstanceOnlyResponse(CogsDate.ofDateTime("2020-01-01T00:00:00Z"), "Ma PI modifiée");
        when(ddiRepository.getStoredItems(any())).thenReturn(stored);

        // When
        ddiService.updateFullPhysicalInstance("fr.insee", "pi-1", incoming);

        // Then : date à « maintenant » selon l'horloge injectée
        ArgumentCaptor<Ddi4Response> saved = ArgumentCaptor.forClass(Ddi4Response.class);
        verify(ddiRepository).updateFullPhysicalInstance(eq("fr.insee"), eq("pi-1"), saved.capture());
        assertEquals(
                CogsDate.ofDateTime("2026-08-03T10:00:00+02:00"),
                saved.getValue().physicalInstance().getFirst().versionDate());
    }

    /**
     * Le front renvoie tout en v1. Un item stocké en v2 réécrit en v1 serait une version fantôme que
     * Colectica ne sert jamais : il est écrit à sa version stockée, et sans modification de contenu il
     * garde sa date stockée.
     */
    @Test
    void shouldWriteUnchangedItemAtItsStoredVersionWithItsStoredDateOnFullUpdate() {
        CogsDate storedDate = CogsDate.ofDateTime("2020-01-01T00:00:00Z");
        Ddi4Response stored = physicalInstanceOnlyResponse(storedDate, "Ma PI", "2");
        Ddi4Response incoming = physicalInstanceOnlyResponse(CogsDate.ofDateTime("2026-01-01T00:00:00Z"), "Ma PI", "1");
        when(ddiRepository.getStoredItems(any())).thenReturn(stored);

        ddiService.updateFullPhysicalInstance("fr.insee", "pi-1", incoming);

        ArgumentCaptor<Ddi4Response> saved = ArgumentCaptor.forClass(Ddi4Response.class);
        verify(ddiRepository).updateFullPhysicalInstance(eq("fr.insee"), eq("pi-1"), saved.capture());
        Ddi4PhysicalInstance savedPhysicalInstance =
                saved.getValue().physicalInstance().getFirst();
        assertEquals("2", savedPhysicalInstance.version());
        assertEquals(storedDate, savedPhysicalInstance.versionDate());
    }

    /**
     * La relecture d'une grosse PI coûte des dizaines de secondes (set Colectica complet) et le PUT
     * ne renvoie plus l'instance : le service ne la relit donc pas après l'écriture.
     */
    @Test
    void shouldNotReadPhysicalInstanceBackAfterFullUpdate() {
        Ddi4Response stored = physicalInstanceOnlyResponse(CogsDate.ofDateTime("2020-01-01T00:00:00Z"), "Ma PI");
        when(ddiRepository.getStoredItems(any())).thenReturn(stored);

        ddiService.updateFullPhysicalInstance("fr.insee", "pi-1", stored);

        verify(ddiRepository).updateFullPhysicalInstance(eq("fr.insee"), eq("pi-1"), any());
        verify(ddiRepository, never()).getPhysicalInstance(anyString(), anyString());
    }

    /**
     * Valeurs sentinelles (#1566) : les labels de la MMVR et de sa CodeList de sentinelles sont
     * obligatoires — un payload qui les omet est rejeté avant toute écriture.
     */
    @Test
    void shouldRejectFullUpdateWhenMmvrHasNoLabel() {
        Ddi4ManagedMissingValuesRepresentation mmvrSansLabel = new Ddi4ManagedMissingValuesRepresentation(
                Ddi4ManagedMissingValuesRepresentation.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:mmvr-1:1",
                "fr.insee",
                "mmvr-1",
                "1",
                null,
                List.of(new CodeRepresentation(
                        CodeRepresentation.TYPE_NAME, false, Reference.of("fr.insee", "cl-sent", "1", "CodeList"))));
        Ddi4Response incoming =
                new Ddi4Response(Ddi4Response.SCHEMA_ID, null, null, null, null, null, null, List.of(mmvrSansLabel));

        InvalidSentinelValuesException exception = assertThrows(
                InvalidSentinelValuesException.class,
                () -> ddiService.updateFullPhysicalInstance("fr.insee", "pi-1", incoming));

        assertTrue(exception.getMessage().contains("mmvr-1"));
        assertEquals(InvalidSentinelValuesException.Code.DDI_SENTINEL_REPRESENTATION_LABEL_REQUIRED, exception.code());
        assertEquals("mmvr-1", exception.params().get("id"));
        verify(ddiRepository, never()).updateFullPhysicalInstance(anyString(), anyString(), any());
    }

    @Test
    void shouldRejectFullUpdateWhenTwoVariablesShareTheSameName() {
        Ddi4Variable first = new Ddi4Variable(
                Ddi4Variable.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:v1:1",
                "fr.insee",
                "v1",
                "1",
                null,
                LangStrings.of("fr-FR", "AGE"),
                LangStrings.of("fr-FR", "Âge"),
                null,
                null,
                null);
        Ddi4Variable second = new Ddi4Variable(
                Ddi4Variable.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:v2:1",
                "fr.insee",
                "v2",
                "1",
                null,
                LangStrings.of("fr-FR", "AGE"),
                LangStrings.of("fr-FR", "Âge révolu"),
                null,
                null,
                null);
        Ddi4Response incoming =
                new Ddi4Response(Ddi4Response.SCHEMA_ID, null, null, null, List.of(first, second), null, null, null);

        DuplicateDdiValueException exception = assertThrows(
                DuplicateDdiValueException.class,
                () -> ddiService.updateFullPhysicalInstance("fr.insee", "pi-1", incoming));

        assertEquals(DuplicateDdiValueException.Code.DDI_DUPLICATE_VARIABLE_NAME, exception.code());
        verify(ddiRepository, never()).updateFullPhysicalInstance(anyString(), anyString(), any());
    }

    @Test
    void shouldRejectFullUpdateWhenSentinelCodeListHasNoLabel() {
        Ddi4ManagedMissingValuesRepresentation mmvr = new Ddi4ManagedMissingValuesRepresentation(
                Ddi4ManagedMissingValuesRepresentation.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:mmvr-1:1",
                "fr.insee",
                "mmvr-1",
                "1",
                LangStrings.of("fr-FR", "Sentinelles"),
                List.of(new CodeRepresentation(
                        CodeRepresentation.TYPE_NAME, false, Reference.of("fr.insee", "cl-sent", "1", "CodeList"))));
        // La CodeList de sentinelles référencée par la MMVR est dans le payload, sans label.
        Ddi4CodeList sentinelCodeListSansLabel = new Ddi4CodeList(
                Ddi4CodeList.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:cl-sent:1",
                "fr.insee",
                "cl-sent",
                "1",
                null,
                null,
                List.of());
        Ddi4Response incoming = new Ddi4Response(
                Ddi4Response.SCHEMA_ID,
                null,
                null,
                null,
                null,
                List.of(sentinelCodeListSansLabel),
                null,
                List.of(mmvr));

        InvalidSentinelValuesException exception = assertThrows(
                InvalidSentinelValuesException.class,
                () -> ddiService.updateFullPhysicalInstance("fr.insee", "pi-1", incoming));

        assertTrue(exception.getMessage().contains("cl-sent"));
        assertEquals(InvalidSentinelValuesException.Code.DDI_SENTINEL_CODE_LIST_LABEL_REQUIRED, exception.code());
        assertEquals("cl-sent", exception.params().get("id"));
        verify(ddiRepository, never()).updateFullPhysicalInstance(anyString(), anyString(), any());
    }

    @Test
    void shouldAcceptFullUpdateWhenSentinelLabelsArePresent() {
        Ddi4ManagedMissingValuesRepresentation mmvr = new Ddi4ManagedMissingValuesRepresentation(
                Ddi4ManagedMissingValuesRepresentation.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:mmvr-1:1",
                "fr.insee",
                "mmvr-1",
                "1",
                LangStrings.of("fr-FR", "Sentinelles"),
                List.of(new CodeRepresentation(
                        CodeRepresentation.TYPE_NAME, false, Reference.of("fr.insee", "cl-sent", "1", "CodeList"))));
        Ddi4CodeList sentinelCodeList = new Ddi4CodeList(
                Ddi4CodeList.TYPE_NAME,
                null,
                "urn:ddi:fr.insee:cl-sent:1",
                "fr.insee",
                "cl-sent",
                "1",
                LangStrings.of("fr-FR", "Sentinelles"),
                null,
                List.of());
        Ddi4Response incoming = new Ddi4Response(
                Ddi4Response.SCHEMA_ID, null, null, null, null, List.of(sentinelCodeList), null, List.of(mmvr));
        when(ddiRepository.getStoredItems(any())).thenReturn(null);

        ddiService.updateFullPhysicalInstance("fr.insee", "pi-1", incoming);

        verify(ddiRepository).updateFullPhysicalInstance(eq("fr.insee"), eq("pi-1"), any());
    }

    private static Ddi4Response physicalInstanceOnlyResponse(CogsDate date, String title) {
        return physicalInstanceOnlyResponse(date, title, "1");
    }

    private static Ddi4Response physicalInstanceOnlyResponse(CogsDate date, String title, String version) {
        Ddi4PhysicalInstance physicalInstance = new Ddi4PhysicalInstance(
                Ddi4PhysicalInstance.TYPE_NAME,
                date,
                Reference.synthesizeUrn("fr.insee", "pi-1", version),
                "fr.insee",
                "pi-1",
                version,
                null,
                new Citation(List.of(new LangString("fr", title))),
                null);
        return new Ddi4Response(Ddi4Response.SCHEMA_ID, null, List.of(physicalInstance), null, null, null, null, null);
    }

    @Test
    void creating_a_physical_instance_ignores_the_description_when_it_is_hidden() {
        ddiService = new DDIServiceImpl(
                ddiRepository, seriesCreatorsPort, operationIrisPort, FIXED_CLOCK, Set.of("description"));
        CreatePhysicalInstanceRequest request = new CreatePhysicalInstanceRequest(
                "PI", "Structure : PI", "Enregistrement logique : PI", "su", "fr.insee", "g", "fr.insee", "Saisie");

        ddiService.createPhysicalInstance(request);

        verify(ddiRepository)
                .createPhysicalInstance(new CreatePhysicalInstanceRequest(
                        "PI",
                        "Structure : PI",
                        "Enregistrement logique : PI",
                        "su",
                        "fr.insee",
                        "g",
                        "fr.insee",
                        null));
    }

    @Test
    void updating_a_physical_instance_keeps_the_stored_description_when_it_is_hidden() {
        ddiService = new DDIServiceImpl(
                ddiRepository, seriesCreatorsPort, operationIrisPort, FIXED_CLOCK, Set.of("description"));
        UpdatePhysicalInstanceRequest request = new UpdatePhysicalInstanceRequest(
                "PI", "Structure : PI", "Enregistrement logique : PI", null, null, null, null, "Saisie");

        ddiService.updatePhysicalInstance("fr.insee", "pi", request);

        verify(ddiRepository)
                .updatePhysicalInstance(
                        "fr.insee",
                        "pi",
                        new UpdatePhysicalInstanceRequest(
                                "PI", "Structure : PI", "Enregistrement logique : PI", null, null, null, null, null));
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
        Ddi4Response expectedResponse =
                new Ddi4Response("new-schema", List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null);
        when(ddiRepository.createPhysicalInstance(request)).thenReturn(expectedResponse);

        // When
        Ddi4Response result = ddiService.createPhysicalInstance(request);

        // Then
        assertNotNull(result);
        assertEquals("new-schema", result.schema());
        verify(ddiRepository).createPhysicalInstance(request);
    }

    @Test
    void shouldGetGroups() {
        // Given
        List<PartialGroup> expectedGroups = List.of(
                new PartialGroup("group-1", "Base permanente des équipements", new Date(), "fr.insee", List.of()),
                new PartialGroup("group-2", "Recensement de la population", new Date(), "fr.insee", List.of()));
        when(ddiRepository.getGroups()).thenReturn(expectedGroups);

        // When
        List<PartialGroup> result = ddiService.getGroups();

        // Then : tri par label en ordre croissant (A-Z)
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("group-1", result.get(0).id());
        assertEquals("Base permanente des équipements", result.get(0).label());
        assertEquals("group-2", result.get(1).id());
        assertEquals("Recensement de la population", result.get(1).label());

        verify(ddiRepository).getGroups();
    }

    @Test
    void getGroups_shouldBeSortedByLabelAscending() {
        when(ddiRepository.getGroups())
                .thenReturn(List.of(
                        new PartialGroup("g-a", "alpha", new Date(), "fr.insee", List.of()),
                        new PartialGroup("g-c", "Charlie", new Date(), "fr.insee", List.of()),
                        new PartialGroup("g-b", "Bravo", new Date(), "fr.insee", List.of())));

        List<PartialGroup> result = ddiService.getGroups();

        assertEquals(
                List.of("alpha", "Bravo", "Charlie"),
                result.stream().map(PartialGroup::label).toList());
    }

    @Test
    void getGroupsFilteredByStamp_shouldBeSortedByLabelAscending() {
        String iri = "http://id.insee.fr/operations/serie/s1001";
        when(ddiRepository.getGroups())
                .thenReturn(List.of(
                        new PartialGroup("g-c", "Charlie", null, "fr.insee", List.of(iri)),
                        new PartialGroup("g-a", "alpha", null, "fr.insee", List.of(iri))));
        when(seriesCreatorsPort.getCreatorsForSeries(Set.of(iri))).thenReturn(Map.of(iri, List.of("stamp-A")));

        List<PartialGroup> result = ddiService.getGroupsFilteredByStamp(Set.of("stamp-A"));

        assertEquals(
                List.of("alpha", "Charlie"),
                result.stream().map(PartialGroup::label).toList());
    }

    @Test
    void shouldGetDdi4Group() {
        // Given
        String agencyId = "fr.insee";
        String groupId = "10a689ce-7006-429b-8e84-036b7787b422";

        Citation citation = new Citation(LangStrings.of("fr-FR", "Base permanente des équipements"));
        Reference suRef1 = Reference.of(agencyId, "su-1", "1", "StudyUnit");
        Reference suRef2 = Reference.of(agencyId, "su-2", "1", "StudyUnit");

        Ddi4Group group = new Ddi4Group(
                Ddi4Group.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-09T09:00:00Z"),
                "urn:ddi:fr.insee:" + groupId + ":1",
                agencyId,
                groupId,
                "1",
                "bauhaus",
                citation,
                List.of(suRef1, suRef2),
                List.of("http://id.insee.fr/operations/serie/s1001"),
                "insee:StatisticalOperationSeries");

        Ddi4StudyUnit studyUnit1 = new Ddi4StudyUnit(
                Ddi4StudyUnit.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-09T09:00:00Z"),
                "urn:ddi:fr.insee:su-1:1",
                agencyId,
                "su-1",
                "1",
                new Citation(LangStrings.of("fr-FR", "BPE 2021")),
                "http://id.insee.fr/operations/operation/op1",
                null);

        Ddi4StudyUnit studyUnit2 = new Ddi4StudyUnit(
                Ddi4StudyUnit.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-09T09:00:00Z"),
                "urn:ddi:fr.insee:su-2:1",
                agencyId,
                "su-2",
                "1",
                new Citation(LangStrings.of("fr-FR", "BPE 2022")),
                "http://id.insee.fr/operations/operation/op2",
                null);

        Reference topLevelRef = Reference.of(agencyId, groupId, "1", "Group");

        Ddi4GroupResponse expectedResponse =
                new Ddi4GroupResponse("ddi:4.0", List.of(topLevelRef), List.of(group), List.of(studyUnit1, studyUnit2));

        when(ddiRepository.getGroup(agencyId, groupId)).thenReturn(expectedResponse);

        // When
        Ddi4GroupResponse result = ddiService.getDdi4Group(agencyId, groupId);

        // Then
        assertNotNull(result);
        assertEquals("ddi:4.0", result.schema());
        assertEquals(1, result.group().size());
        assertEquals(groupId, result.group().get(0).id());
        assertEquals(
                "Base permanente des équipements",
                result.group().get(0).citation().title().get(0).value());
        assertEquals(2, result.studyUnit().size());
        // tri par label décroissant (Z-A) : 2022 avant 2021
        assertEquals(
                "BPE 2022", result.studyUnit().get(0).citation().title().get(0).value());
        assertEquals(
                "BPE 2021", result.studyUnit().get(1).citation().title().get(0).value());

        verify(ddiRepository).getGroup(agencyId, groupId);
    }

    @Test
    void getDdi4Group_shouldSortStudyUnitsByLabelDescending() {
        String agencyId = "fr.insee";
        String groupId = "g1";
        Ddi4StudyUnit su2012 = studyUnitWithTitle("su-2012", "Enquête innovation 2012");
        Ddi4StudyUnit su2014 = studyUnitWithTitle("su-2014", "Enquête innovation 2014");
        Ddi4StudyUnit su2010 = studyUnitWithTitle("su-2010", "Enquête innovation 2010");
        when(ddiRepository.getGroup(agencyId, groupId))
                .thenReturn(new Ddi4GroupResponse("ddi:4.0", List.of(), List.of(), List.of(su2012, su2014, su2010)));

        Ddi4GroupResponse result = ddiService.getDdi4Group(agencyId, groupId);

        assertEquals(
                List.of("Enquête innovation 2014", "Enquête innovation 2012", "Enquête innovation 2010"),
                result.studyUnit().stream()
                        .map(su -> su.citation().title().get(0).value())
                        .toList());
    }

    @Test
    void getDdi4Group_shouldThrowGroupNotFoundWhenColecticaDoesNotKnowTheGroup() {
        when(ddiRepository.getGroup("fr.insee", "unknown")).thenReturn(null);

        DdiItemNotFoundException exception =
                assertThrows(DdiItemNotFoundException.class, () -> ddiService.getDdi4Group("fr.insee", "unknown"));

        assertEquals(DdiItemNotFoundException.Code.DDI_GROUP_NOT_FOUND, exception.code());
        assertEquals(Map.of("agencyId", "fr.insee", "id", "unknown"), exception.params());
    }

    @Test
    void getDdi4PhysicalInstance_shouldThrowPhysicalInstanceNotFoundWhenColecticaDoesNotKnowIt() {
        when(ddiRepository.getPhysicalInstance("fr.insee", "unknown")).thenReturn(null);

        DdiItemNotFoundException exception = assertThrows(
                DdiItemNotFoundException.class, () -> ddiService.getDdi4PhysicalInstance("fr.insee", "unknown"));

        assertEquals(DdiItemNotFoundException.Code.DDI_PHYSICAL_INSTANCE_NOT_FOUND, exception.code());
    }

    private Ddi4StudyUnit studyUnitWithTitle(String id, String title) {
        return new Ddi4StudyUnit(
                Ddi4StudyUnit.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-09T09:00:00Z"),
                "urn:ddi:fr.insee:" + id + ":1",
                "fr.insee",
                id,
                "1",
                new Citation(LangStrings.of("fr-FR", title)),
                "http://id.insee.fr/operations/operation/op",
                null);
    }

    @Test
    void shouldGetMutualizedCodesLists() {
        // Given
        List<PartialCodesList> expectedCodesLists = List.of(
                new PartialCodesList(
                        "fc65a527-a04b-4505-85de-0a181e54dbad",
                        "NAF rév. 2, 2008 - Niveau 5 - Sous-classes",
                        new Date(),
                        "fr.insee"),
                new PartialCodesList("another-id", "Another Code List", new Date(), "fr.insee"));
        when(ddiRepository.getMutualizedCodesLists()).thenReturn(expectedCodesLists);

        // When
        List<PartialCodesList> result = ddiService.getMutualizedCodesLists();

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
        assertEquals("fc65a527-a04b-4505-85de-0a181e54dbad", result.get(0).id());
        assertEquals("NAF rév. 2, 2008 - Niveau 5 - Sous-classes", result.get(0).label());
        assertEquals("fr.insee", result.get(0).agency());
        assertEquals("another-id", result.get(1).id());
        assertEquals("Another Code List", result.get(1).label());

        verify(ddiRepository).getMutualizedCodesLists();
    }

    @Test
    void evictMutualizedCodesListsCache_delegatesToRepository() {
        ddiService.evictMutualizedCodesListsCache();

        verify(ddiRepository).evictMutualizedCodesListsCache();
    }

    @Test
    void shouldGetMutualizedCodesListDelegatingToRepository() {
        // Given
        String agencyId = "fr.insee";
        String id = "fc65a527-a04b-4505-85de-0a181e54dbad";
        Ddi4Response expectedResponse =
                new Ddi4Response("ddi:4.0", List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null);
        when(ddiRepository.getMutualizedCodesList(agencyId, id)).thenReturn(expectedResponse);

        // When
        Ddi4Response result = ddiService.getMutualizedCodesList(agencyId, id);

        // Then
        assertSame(expectedResponse, result);
        verify(ddiRepository).getMutualizedCodesList(agencyId, id);
    }

    @Test
    void getMutualizedCodeListCodes_delegatesToTheRepository() {
        MutualizedCodeListCodes codes = new MutualizedCodeListCodes("fr.insee", "cl-1", "3", "Activités", List.of());
        when(ddiRepository.getMutualizedCodeListCodes("fr.insee", "cl-1")).thenReturn(codes);

        assertSame(codes, ddiService.getMutualizedCodeListCodes("fr.insee", "cl-1"));
    }

    @Test
    void shouldGetItemXmlWithVersion() {
        String agency = "fr.insee";
        String id = "c05c0443-fc56-4069-9bea-a9c7300ae0a0";
        String version = "1";
        String expectedXml = "<Fragment><PhysicalInstance/></Fragment>";
        when(ddiRepository.getItemXml(agency, id, version)).thenReturn(expectedXml);

        String result = ddiService.getItemXml(agency, id, version);

        assertEquals(expectedXml, result);
        verify(ddiRepository).getItemXml(agency, id, version);
    }

    @Test
    void shouldGetItemXmlLatestVersion() {
        String agency = "fr.insee";
        String id = "c05c0443-fc56-4069-9bea-a9c7300ae0a0";
        String expectedXml = "<Fragment><PhysicalInstance/></Fragment>";
        when(ddiRepository.getItemXml(agency, id)).thenReturn(expectedXml);

        String result = ddiService.getItemXml(agency, id);

        assertEquals(expectedXml, result);
        verify(ddiRepository).getItemXml(agency, id);
    }

    @Test
    void shouldGetPhysicalInstanceParents() {
        String agencyId = "fr.insee";
        String id = "pi-123";
        PhysicalInstanceParents expected = new PhysicalInstanceParents("fr.insee", "su-456", "fr.insee", "grp-789");
        when(ddiRepository.getPhysicalInstanceParents(agencyId, id)).thenReturn(expected);

        PhysicalInstanceParents result = ddiService.getPhysicalInstanceParents(agencyId, id);

        assertNotNull(result);
        assertEquals("su-456", result.studyUnitId());
        assertEquals("grp-789", result.groupId());
        verify(ddiRepository).getPhysicalInstanceParents(agencyId, id);
    }

    @Test
    void shouldGetPhysicalInstanceParents_resolvesCreatorStampsOfParentGroup() {
        String agencyId = "fr.insee";
        String id = "pi-123";
        String seriesIri = "http://id.insee.fr/operations/serie/s1001";

        when(ddiRepository.getPhysicalInstanceParents(agencyId, id))
                .thenReturn(new PhysicalInstanceParents("fr.insee", "su-456", "fr.insee", "grp-789"));
        when(ddiRepository.getGroupSeriesIris("fr.insee", "grp-789")).thenReturn(List.of(seriesIri));
        when(seriesCreatorsPort.getCreatorsForSeries(List.of(seriesIri)))
                .thenReturn(Map.of(seriesIri, List.of("stamp-A", "stamp-B")));

        PhysicalInstanceParents result = ddiService.getPhysicalInstanceParents(agencyId, id);

        assertNotNull(result);
        assertEquals("grp-789", result.groupId());
        assertEquals(Set.of("stamp-A", "stamp-B"), Set.copyOf(result.stamps()));
    }

    @Test
    void shouldGetPhysicalInstanceParents_keepsTheLabelsResolvedByTheRepository() {
        String agencyId = "fr.insee";
        String id = "pi-123";

        when(ddiRepository.getPhysicalInstanceParents(agencyId, id))
                .thenReturn(new PhysicalInstanceParents(
                        "fr.insee",
                        "su-456",
                        "Enquête emploi 2024",
                        "fr.insee",
                        "grp-789",
                        "Base permanente des équipements",
                        List.of()));
        when(ddiRepository.getGroupSeriesIris("fr.insee", "grp-789")).thenReturn(List.of());

        PhysicalInstanceParents result = ddiService.getPhysicalInstanceParents(agencyId, id);

        assertEquals("Base permanente des équipements", result.groupLabel());
        assertEquals("Enquête emploi 2024", result.studyUnitLabel());
    }

    @Test
    void shouldGetPhysicalInstanceParents_doesNotFetchTheWholeGroup() {
        String agencyId = "fr.insee";
        String id = "pi-123";

        when(ddiRepository.getPhysicalInstanceParents(agencyId, id))
                .thenReturn(new PhysicalInstanceParents("fr.insee", "su-456", "fr.insee", "grp-789"));
        when(ddiRepository.getGroupSeriesIris("fr.insee", "grp-789")).thenReturn(List.of());

        ddiService.getPhysicalInstanceParents(agencyId, id);

        verify(ddiRepository, never()).getGroup(anyString(), anyString());
    }

    @Test
    void shouldGetPhysicalInstanceParents_exposesTheSeriesAndOperationMirroredByTheParents() {
        String seriesIri = "http://id.insee.fr/operations/serie/s1001";
        String operationIri = "http://id.insee.fr/operations/operation/s2001";

        when(ddiRepository.getPhysicalInstanceParents("fr.insee", "pi-123"))
                .thenReturn(new PhysicalInstanceParents("fr.insee", "su-456", "fr.insee", "grp-789"));
        when(ddiRepository.getGroupSeriesIris("fr.insee", "grp-789")).thenReturn(List.of(seriesIri));
        when(ddiRepository.getStudyUnitOperationIri("fr.insee", "su-456")).thenReturn(Optional.of(operationIri));

        PhysicalInstanceParents result = ddiService.getPhysicalInstanceParents("fr.insee", "pi-123");

        assertEquals(seriesIri, result.seriesIri());
        assertEquals(operationIri, result.operationIri());
    }

    @Test
    void shouldGetPhysicalInstanceParents_leavesTheMirroredIrisEmptyForParentsOutsideTheOperationsModule() {
        when(ddiRepository.getPhysicalInstanceParents("fr.insee", "pi-123"))
                .thenReturn(new PhysicalInstanceParents("fr.insee", "su-456", "fr.insee", "grp-789"));
        when(ddiRepository.getGroupSeriesIris("fr.insee", "grp-789")).thenReturn(List.of());
        when(ddiRepository.getStudyUnitOperationIri("fr.insee", "su-456")).thenReturn(Optional.empty());

        PhysicalInstanceParents result = ddiService.getPhysicalInstanceParents("fr.insee", "pi-123");

        assertNull(result.seriesIri());
        assertNull(result.operationIri());
    }

    @Test
    void shouldGetPhysicalInstancesFilteredByStamp_keepsOnlyInstancesOfUserGroups() {
        String iri1 = "http://id.insee.fr/operations/serie/s1";
        String iri2 = "http://id.insee.fr/operations/serie/s2";
        when(ddiRepository.getGroups()).thenReturn(List.of(groupWithSeries("g1", iri1), groupWithSeries("g2", iri2)));
        when(seriesCreatorsPort.getCreatorsForSeries(Set.of(iri1, iri2)))
                .thenReturn(Map.of(iri1, List.of("stamp-A"), iri2, List.of("stamp-B")));
        when(ddiRepository.getPhysicalInstanceSearchRows())
                .thenReturn(List.of(searchRow("pi-1", "PI 1", "g1"), searchRow("pi-2", "PI 2", "g2")));

        List<PartialPhysicalInstance> result = ddiService.getPhysicalInstancesFilteredByStamp(Set.of("stamp-A"));

        assertEquals(
                List.of("pi-1"),
                result.stream().map(PartialPhysicalInstance::id).toList());
        assertEquals("fr.insee", result.getFirst().agency());
        assertEquals("PI 1", result.getFirst().label());
    }

    @Test
    void shouldGetPhysicalInstancesFilteredByStamp_resolvesCreatorsInOneQueryWithoutReadingEachInstance() {
        String iri1 = "http://id.insee.fr/operations/serie/s1";
        String iri2 = "http://id.insee.fr/operations/serie/s2";
        when(ddiRepository.getGroups()).thenReturn(List.of(groupWithSeries("g1", iri1), groupWithSeries("g2", iri2)));
        when(seriesCreatorsPort.getCreatorsForSeries(Set.of(iri1, iri2))).thenReturn(Map.of(iri1, List.of("stamp-A")));
        when(ddiRepository.getPhysicalInstanceSearchRows())
                .thenReturn(List.of(
                        searchRow("pi-1", "PI 1", "g1"),
                        searchRow("pi-2", "PI 2", "g1"),
                        searchRow("pi-3", "PI 3", "g2")));

        List<PartialPhysicalInstance> result = ddiService.getPhysicalInstancesFilteredByStamp(Set.of("stamp-A"));

        assertEquals(2, result.size());
        verify(seriesCreatorsPort, times(1)).getCreatorsForSeries(any());
        verify(ddiRepository, never()).getPhysicalInstanceParents(anyString(), anyString());
        verify(ddiRepository, never()).getGroup(anyString(), anyString());
    }

    @Test
    void shouldGetPhysicalInstancesFilteredByStamp_skipsInstancesWithoutStudyUnit() {
        String iri = "http://id.insee.fr/operations/serie/s1";
        when(ddiRepository.getGroups()).thenReturn(List.of(groupWithSeries("g1", iri)));
        when(seriesCreatorsPort.getCreatorsForSeries(Set.of(iri))).thenReturn(Map.of(iri, List.of("stamp-A")));
        PhysicalInstanceSearchRow orphan = new PhysicalInstanceSearchRow(
                "fr.insee",
                "pi-orphan",
                "Orphan",
                new Date(),
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                List.of());
        when(ddiRepository.getPhysicalInstanceSearchRows())
                .thenReturn(List.of(searchRow("pi-1", "PI 1", "g1"), orphan));

        List<PartialPhysicalInstance> result = ddiService.getPhysicalInstancesFilteredByStamp(Set.of("stamp-A"));

        assertEquals(
                List.of("pi-1"),
                result.stream().map(PartialPhysicalInstance::id).toList());
    }

    private PartialGroup groupWithSeries(String groupId, String... seriesIris) {
        return new PartialGroup(groupId, "Group " + groupId, null, "fr.insee", List.of(seriesIris));
    }

    private PhysicalInstanceSearchRow searchRow(String piId, String label, String groupId) {
        return new PhysicalInstanceSearchRow(
                "fr.insee",
                piId,
                label,
                new Date(),
                "fr.insee",
                "su-" + piId,
                "Study",
                "fr.insee",
                groupId,
                "Group",
                List.of(),
                List.of());
    }

    @Test
    void shouldReturnNullWhenItemXmlNotFound() {
        when(ddiRepository.getItemXml("fr.insee", "unknown-id", "1")).thenReturn(null);

        String result = ddiService.getItemXml("fr.insee", "unknown-id", "1");

        assertNull(result);
    }

    @Test
    void shouldGetGroupsFilteredByStamp_returnsMatchingGroups() {
        String iri1 = "http://id.insee.fr/operations/serie/s1001";
        String iri2 = "http://id.insee.fr/operations/serie/s1002";

        List<PartialGroup> allGroups = List.of(
                new PartialGroup("g1", "Group 1", null, "fr.insee", List.of(iri1)),
                new PartialGroup("g2", "Group 2", null, "fr.insee", List.of(iri2)));
        when(ddiRepository.getGroups()).thenReturn(allGroups);
        when(seriesCreatorsPort.getCreatorsForSeries(Set.of(iri1, iri2))).thenReturn(Map.of(iri1, List.of("stamp-A")));

        List<PartialGroup> result = ddiService.getGroupsFilteredByStamp(Set.of("stamp-A"));

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("g1", result.getFirst().id());
    }

    @Test
    void shouldGetStudyUnitXmlByOperationIri_returnsXmlWhenFound() {
        String operationIri = "http://id.insee.fr/operations/operation/op1";
        String expectedXml = "<StudyUnit><r:UserID>http://id.insee.fr/operations/operation/op1</r:UserID></StudyUnit>";
        when(ddiRepository.findStudyUnitXmlByOperationIri(operationIri, null)).thenReturn(Optional.of(expectedXml));

        Optional<String> result = ddiService.getStudyUnitXmlByOperationIri(operationIri, null);

        assertTrue(result.isPresent());
        assertEquals(expectedXml, result.get());
        verify(ddiRepository).findStudyUnitXmlByOperationIri(operationIri, null);
    }

    @Test
    void shouldGetStudyUnitXmlByOperationIri_returnsEmptyWhenNotFound() {
        String operationIri = "http://id.insee.fr/operations/operation/unknown";
        when(ddiRepository.findStudyUnitXmlByOperationIri(operationIri, null)).thenReturn(Optional.empty());

        Optional<String> result = ddiService.getStudyUnitXmlByOperationIri(operationIri, null);

        assertFalse(result.isPresent());
        verify(ddiRepository).findStudyUnitXmlByOperationIri(operationIri, null);
    }

    @Test
    void shouldGetStudyUnitByOperationIri_returnsDdi4WhenFound() {
        String operationIri = "http://id.insee.fr/operations/operation/op1";
        Ddi4StudyUnitResponse expected =
                new Ddi4StudyUnitResponse(Ddi4Response.SCHEMA_ID, List.of(), List.of(), List.of());
        when(ddiRepository.findStudyUnitByOperationIri(operationIri, null)).thenReturn(Optional.of(expected));

        Optional<Ddi4StudyUnitResponse> result = ddiService.getStudyUnitByOperationIri(operationIri, null);

        assertTrue(result.isPresent());
        assertEquals(expected, result.get());
        verify(ddiRepository).findStudyUnitByOperationIri(operationIri, null);
    }

    @Test
    void shouldGetStudyUnitByOperationIri_returnsEmptyWhenNotFound() {
        String operationIri = "http://id.insee.fr/operations/operation/unknown";
        when(ddiRepository.findStudyUnitByOperationIri(operationIri, null)).thenReturn(Optional.empty());

        assertFalse(ddiService.getStudyUnitByOperationIri(operationIri, null).isPresent());
        verify(ddiRepository).findStudyUnitByOperationIri(operationIri, null);
    }

    /** #1176 : la date de mise à jour s'entend à 0:00:00, heure de Paris. */
    @Test
    void getStudyUnitXmlByOperationIri_filtersFromMidnightParisTimeOfTheGivenDate() {
        String operationIri = "http://id.insee.fr/operations/operation/op1";
        Instant midnightInParis = Instant.parse("2026-03-31T22:00:00Z");
        when(ddiRepository.findStudyUnitXmlByOperationIri(operationIri, midnightInParis))
                .thenReturn(Optional.of("<StudyUnit/>"));

        assertEquals(
                Optional.of("<StudyUnit/>"),
                ddiService.getStudyUnitXmlByOperationIri(operationIri, LocalDate.of(2026, 4, 1)));
    }

    @Test
    void getStudyUnitByOperationIri_filtersFromMidnightParisTimeOfTheGivenDate() {
        String operationIri = "http://id.insee.fr/operations/operation/op1";
        Instant midnightInParis = Instant.parse("2026-01-14T23:00:00Z");
        Ddi4StudyUnitResponse expected =
                new Ddi4StudyUnitResponse(Ddi4Response.SCHEMA_ID, List.of(), List.of(), List.of());
        when(ddiRepository.findStudyUnitByOperationIri(operationIri, midnightInParis))
                .thenReturn(Optional.of(expected));

        assertEquals(
                Optional.of(expected), ddiService.getStudyUnitByOperationIri(operationIri, LocalDate.of(2026, 1, 15)));
    }

    /** Une StudyUnit peut désigner son opération par l'une ou l'autre de ses IRI. */
    @Test
    void shouldGetPhysicalInstancesByOperation_looksUpEveryIriOfTheOperation() {
        List<String> iris =
                List.of("http://id.insee.fr/operations/operation/s1268", "http://bauhaus/operations/operation/s1268");
        when(operationIrisPort.irisOf("s1268")).thenReturn(iris);
        List<PartialPhysicalInstance> expected =
                List.of(new PartialPhysicalInstance("pi-1", "Individus", null, "fr.insee"));
        when(ddiRepository.findPhysicalInstancesByOperationIris(iris)).thenReturn(expected);

        assertEquals(expected, ddiService.getPhysicalInstancesByOperation("s1268"));
    }

    /** Les études où ranger un fichier de l'opération, quelle que soit l'IRI qui la désigne. */
    @Test
    void shouldGetStudyUnitsByOperation_looksUpEveryIriOfTheOperation() {
        List<String> iris =
                List.of("http://id.insee.fr/operations/operation/s1268", "http://bauhaus/operations/operation/s1268");
        when(operationIrisPort.irisOf("s1268")).thenReturn(iris);
        List<OperationStudyUnit> expected =
                List.of(new OperationStudyUnit("fr.insee", "su-1", "Alpha", "fr.insee", "grp-1", "Série"));
        when(ddiRepository.findStudyUnitsByOperationIris(iris)).thenReturn(expected);

        assertEquals(expected, ddiService.getStudyUnitsByOperation("s1268"));
    }

    @Test
    void shouldGetGroupsFilteredByStamp_returnsAllGroups_whenAdmin() {
        String iri1 = "http://id.insee.fr/operations/serie/s1001";
        String iri2 = "http://id.insee.fr/operations/serie/s1002";

        List<PartialGroup> allGroups = List.of(
                new PartialGroup("g1", "Group 1", null, "fr.insee", List.of(iri1)),
                new PartialGroup("g2", "Group 2", null, "fr.insee", List.of(iri2)));
        when(ddiRepository.getGroups()).thenReturn(allGroups);
        when(seriesCreatorsPort.getCreatorsForSeries(Set.of(iri1, iri2)))
                .thenReturn(Map.of(iri1, List.of("stamp-A"), iri2, List.of("stamp-B")));

        List<PartialGroup> result = ddiService.getGroupsFilteredByStamp(Set.of("stamp-A", "stamp-B"));

        assertNotNull(result);
        assertEquals(2, result.size());
    }

    /**
     * Le GET de référence exclut volontairement les CodeList/Category du payload : si la
     * réconciliation s'appuyait sur lui seul, toute liste de codes accompagnant le PUT passerait
     * pour nouvelle et redaterait, par propagation, les variables qui la référencent — y compris
     * celles que l'utilisateur n'a pas touchées.
     */
    @Test
    void shouldKeepStoredVersionDateOfUntouchedVariableWhenItsCodeListIsPartOfThePayload() {
        // Given : une variable code inchangée, dont la liste de codes (inchangée elle aussi)
        // accompagne le payload parce qu'une autre variable l'a chargée.
        CogsDate storedDate = CogsDate.ofDateTime("2020-01-01T00:00:00Z");
        Ddi4Variable variable = codeVariable(storedDate);
        Ddi4CodeList codeList = sharedCodeList(storedDate);

        when(ddiRepository.getStoredItems(any()))
                .thenReturn(new Ddi4Response(
                        Ddi4Response.SCHEMA_ID, null, null, null, List.of(variable), List.of(codeList), null, null));

        Ddi4Response incoming = new Ddi4Response(
                Ddi4Response.SCHEMA_ID, null, null, null, List.of(variable), List.of(codeList), null, null);

        // When
        ddiService.updateFullPhysicalInstance("fr.insee", "pi-1", incoming);

        // Then
        ArgumentCaptor<Ddi4Response> saved = ArgumentCaptor.forClass(Ddi4Response.class);
        verify(ddiRepository).updateFullPhysicalInstance(eq("fr.insee"), eq("pi-1"), saved.capture());
        assertEquals(storedDate, saved.getValue().variable().getFirst().versionDate());
    }

    /**
     * Le PUT ne relit pas le set complet de la PI (des dizaines de milliers de catégories) : l'état
     * stocké se limite aux items du payload, et les listes seulement référencées n'apportent que leur
     * version — sur laquelle la référence émise en v1 par le front est réalignée.
     */
    @Test
    void shouldAlignReferenceToStoredCodeListOutsideThePayloadOnFullUpdate() {
        CogsDate storedDate = CogsDate.ofDateTime("2020-01-01T00:00:00Z");
        Ddi4Response incoming = new Ddi4Response(
                Ddi4Response.SCHEMA_ID, null, null, null, List.of(codeVariable(storedDate)), null, null, null);
        when(ddiRepository.getStoredItems(incoming))
                .thenReturn(new Ddi4Response(
                        Ddi4Response.SCHEMA_ID,
                        null,
                        null,
                        null,
                        List.of(codeVariable(storedDate, "4")),
                        null,
                        null,
                        null));
        when(ddiRepository.getLatestVersions(anyList()))
                .thenReturn(List.of(Reference.of("fr.insee", "cl-1", "4", Ddi4CodeList.TYPE_NAME)));

        ddiService.updateFullPhysicalInstance("fr.insee", "pi-1", incoming);

        ArgumentCaptor<Ddi4Response> saved = ArgumentCaptor.forClass(Ddi4Response.class);
        verify(ddiRepository).updateFullPhysicalInstance(eq("fr.insee"), eq("pi-1"), saved.capture());
        Ddi4Variable savedVariable = saved.getValue().variable().getFirst();
        assertEquals(
                "4",
                savedVariable
                        .variableRepresentation()
                        .codeRepresentation()
                        .codeListReference()
                        .version());
        assertEquals(storedDate, savedVariable.versionDate());
    }

    private static Ddi4Variable codeVariable(CogsDate date) {
        return codeVariable(date, "1");
    }

    private static Ddi4Variable codeVariable(CogsDate date, String codeListVersion) {
        return new Ddi4Variable(
                Ddi4Variable.TYPE_NAME,
                date,
                Reference.synthesizeUrn("fr.insee", "var-1", "1"),
                "fr.insee",
                "var-1",
                "1",
                null,
                List.of(new LangString("fr", "VAR1")),
                List.of(new LangString("fr", "Variable 1")),
                null,
                new VariableRepresentation(
                        null,
                        new CodeRepresentation(
                                CodeRepresentation.TYPE_NAME,
                                null,
                                Reference.of("fr.insee", "cl-1", codeListVersion, Ddi4CodeList.TYPE_NAME)),
                        null,
                        null,
                        null,
                        null),
                null);
    }

    private static Ddi4CodeList sharedCodeList(CogsDate date) {
        return new Ddi4CodeList(
                Ddi4CodeList.TYPE_NAME,
                date,
                Reference.synthesizeUrn("fr.insee", "cl-1", "1"),
                "fr.insee",
                "cl-1",
                "1",
                List.of(new LangString("fr", "Liste 1")),
                null,
                null);
    }
}
