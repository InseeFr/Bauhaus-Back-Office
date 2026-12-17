package fr.insee.rmes.modules.ddi.physical_instances.domain.services;

import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialStudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.StudyUnitService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.serverside.StudyUnitRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Domain service for DDI StudyUnit items.
 * <p>
 * Inherits common {@code createOrUpdate} logic from {@link AbstractDdiItemService}.
 */
public class DomainStudyUnitService extends AbstractDdiItemService<Ddi4StudyUnit> implements StudyUnitService {

    private static final Logger logger = LoggerFactory.getLogger(DomainStudyUnitService.class);

    private final StudyUnitRepository studyUnitRepository;

    public DomainStudyUnitService(StudyUnitRepository studyUnitRepository) {
        super(studyUnitRepository);
        this.studyUnitRepository = studyUnitRepository;
    }

    @Override
    public List<PartialStudyUnit> getAll() {
        logger.info("Getting all study units");
        return studyUnitRepository.getAll().stream()
                .sorted(LabelComparators.byLabelDescending(PartialStudyUnit::label))
                .toList();
    }

    @Override
    public Optional<Ddi4StudyUnit> find(String agencyId, String id) {
        return studyUnitRepository.find(agencyId, id);
    }

    @Override
    public Optional<Ddi4StudyUnit> findMirroring(Collection<String> operationIris) {
        return studyUnitRepository.findMirroring(operationIris);
    }

    @Override
    public void addPhysicalInstance(Ddi4StudyUnit studyUnit, Reference physicalInstanceReference) {
        logger.info(
                "Adding physical instance to study unit: id={}, piId={}",
                studyUnit.id(),
                physicalInstanceReference.id());
        studyUnitRepository.addPhysicalInstance(studyUnit, physicalInstanceReference);
    }

    @Override
    public void deprecate(Collection<String> studyUnitIds) {
        logger.info("Deprecating {} targeted study unit(s)", studyUnitIds != null ? studyUnitIds.size() : 0);
        studyUnitRepository.deprecate(studyUnitIds);
    }

    @Override
    protected String itemTypeName() {
        return "study unit";
    }
}
