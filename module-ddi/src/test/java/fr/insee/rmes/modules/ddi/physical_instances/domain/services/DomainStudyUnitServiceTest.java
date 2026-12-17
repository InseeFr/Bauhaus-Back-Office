package fr.insee.rmes.modules.ddi.physical_instances.domain.services;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Citation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CogsDate;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangStrings;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialStudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.serverside.StudyUnitRepository;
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
class DomainStudyUnitServiceTest {

    @Mock
    private StudyUnitRepository studyUnitRepository;

    private DomainStudyUnitService studyUnitService;

    @BeforeEach
    void setUp() {
        studyUnitService = new DomainStudyUnitService(studyUnitRepository);
    }

    @Test
    void createOrUpdate_shouldDelegateToRepository() {
        Ddi4StudyUnit studyUnit = new Ddi4StudyUnit(
                Ddi4StudyUnit.TYPE_NAME,
                CogsDate.ofDateTime("2026-04-03T12:00:00Z"),
                "urn:ddi:fr.insee:su-id:1",
                "fr.insee",
                "su-id",
                "1",
                new Citation(LangStrings.of("fr-FR", "Test StudyUnit")),
                "http://id.insee.fr/operations/operation/op1",
                null);

        studyUnitService.createOrUpdate(studyUnit);

        verify(studyUnitRepository).createOrUpdate(studyUnit);
    }

    @Test
    void getAll_shouldDelegateToRepository() {
        List<PartialStudyUnit> expected = List.of(new PartialStudyUnit("su-1", "StudyUnit 1", new Date(), "fr.insee"));
        when(studyUnitRepository.getAll()).thenReturn(expected);

        List<PartialStudyUnit> result = studyUnitService.getAll();

        assertThat(result).isEqualTo(expected);
        verify(studyUnitRepository).getAll();
    }

    @Test
    void getAll_shouldBeSortedByLabelDescending() {
        when(studyUnitRepository.getAll())
                .thenReturn(List.of(
                        new PartialStudyUnit("su-a", "alpha", new Date(), "fr.insee"),
                        new PartialStudyUnit("su-c", "Charlie", new Date(), "fr.insee"),
                        new PartialStudyUnit("su-b", "Bravo", new Date(), "fr.insee")));

        List<PartialStudyUnit> result = studyUnitService.getAll();

        assertThat(result).extracting(PartialStudyUnit::label).containsExactly("Charlie", "Bravo", "alpha");
    }

    @Test
    void findMirroring_shouldDelegateToRepository() {
        List<String> iris = List.of("http://bauhaus/operations/operation/op1");
        Ddi4StudyUnit mirroring = mock(Ddi4StudyUnit.class);
        when(studyUnitRepository.findMirroring(iris)).thenReturn(Optional.of(mirroring));

        assertThat(studyUnitService.findMirroring(iris)).contains(mirroring);
    }

    @Test
    void deprecate_shouldDelegateToRepository() {
        Set<String> ids = Set.of("su-id-1", "su-id-2");

        studyUnitService.deprecate(ids);

        verify(studyUnitRepository).deprecate(ids);
    }
}
