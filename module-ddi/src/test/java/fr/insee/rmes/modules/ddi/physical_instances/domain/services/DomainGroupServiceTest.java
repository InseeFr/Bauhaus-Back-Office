package fr.insee.rmes.modules.ddi.physical_instances.domain.services;

import static fr.insee.rmes.modules.ddi.physical_instances.domain.services.PartialGroupFixtures.groupsInUnsortedOrder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Citation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CogsDate;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Group;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangStrings;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialGroup;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.serverside.GroupRepository;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DomainGroupServiceTest {

    @Mock
    private GroupRepository groupRepository;

    private DomainGroupService groupService;

    @BeforeEach
    void setUp() {
        groupService = new DomainGroupService(groupRepository);
    }

    @Test
    void createOrUpdate_shouldDelegateToRepository() {
        Ddi4Group group = new Ddi4Group(
                Ddi4Group.TYPE_NAME,
                CogsDate.ofDateTime("2026-04-03T12:00:00Z"),
                "urn:ddi:fr.insee:group-id:1",
                "fr.insee",
                "group-id",
                "1",
                "bauhaus-test",
                new Citation(LangStrings.of("fr-FR", "Test Group")),
                List.of(Reference.of("fr.insee", "su-id", "1", "StudyUnit")),
                List.of("http://id.insee.fr/operations/serie/s1001"),
                "insee:StatisticalOperationSeries");

        groupService.createOrUpdate(group);

        verify(groupRepository).createOrUpdate(group);
    }

    @Test
    void getAll_shouldDelegateToRepository() {
        List<PartialGroup> expected = List.of(new PartialGroup("g1", "Group 1", new Date(), "fr.insee", List.of()));
        when(groupRepository.getAll()).thenReturn(expected);

        List<PartialGroup> result = groupService.getAll();

        assertThat(result).isEqualTo(expected);
        verify(groupRepository).getAll();
    }

    @Test
    void getAll_shouldBeSortedByLabelDescending() {
        when(groupRepository.getAll()).thenReturn(groupsInUnsortedOrder());

        List<PartialGroup> result = groupService.getAll();

        assertThat(result).extracting(PartialGroup::label).containsExactly("Charlie", "Bravo", "alpha");
    }

    @Test
    void findMirroring_shouldDelegateToRepository() {
        List<String> iris = List.of("http://bauhaus/operations/serie/s1001");
        Ddi4Group mirroring = mock(Ddi4Group.class);
        when(groupRepository.findMirroring(iris)).thenReturn(Optional.of(mirroring));

        assertThat(groupService.findMirroring(iris)).contains(mirroring);
    }

    @Test
    void deprecate_shouldDelegateToRepository() {
        Set<String> ids = Set.of("group-id-1", "group-id-2");

        groupService.deprecate(ids);

        verify(groupRepository).deprecate(ids);
    }
}
