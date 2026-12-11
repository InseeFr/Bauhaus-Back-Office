package fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica;

import fr.insee.rmes.colectica.client.ColecticaClient;
import fr.insee.rmes.colectica.client.dto.UpdateItemStateRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialStudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.serverside.DDIRepository;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.serverside.StudyUnitRepository;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.Ddi4ToLifecycle33;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ColecticaStudyUnitRepository extends AbstractColecticaItemRepository implements StudyUnitRepository {

    private static final Logger logger = LoggerFactory.getLogger(ColecticaStudyUnitRepository.class);

    private final DDIRepository ddiRepository;

    public ColecticaStudyUnitRepository(
            ColecticaClient colecticaClient,
            ColecticaConfiguration.ColecticaInstanceConfiguration instanceConfiguration,
            Ddi4ToLifecycle33 ddi4ToLifecycle33,
            DDIRepository ddiRepository) {
        super(colecticaClient, instanceConfiguration, ddi4ToLifecycle33);
        this.ddiRepository = ddiRepository;
    }

    @Override
    public List<PartialStudyUnit> getAll() {
        logger.info("Getting all study units from Colectica");
        return ddiRepository.getStudyUnits();
    }

    @Override
    public Optional<Ddi4StudyUnit> find(String agencyId, String id) {
        return ddiRepository.findStudyUnit(agencyId, id);
    }

    @Override
    public Optional<Ddi4StudyUnit> findMirroring(Collection<String> operationIris) {
        return ddiRepository.findStudyUnitMirroring(operationIris);
    }

    @Override
    public void deprecate(Collection<String> studyUnitIds) {
        if (studyUnitIds == null || studyUnitIds.isEmpty()) {
            logger.info("No study unit id provided to deprecate");
            return;
        }
        List<UpdateItemStateRequest.ItemIdentifier> ids = ddiRepository.getStudyUnits().stream()
                .filter(studyUnit -> studyUnitIds.contains(studyUnit.id()))
                .map(studyUnit -> {
                    String agency =
                            studyUnit.agency() != null ? studyUnit.agency() : instanceConfiguration.defaultAgencyId();
                    return new UpdateItemStateRequest.ItemIdentifier(agency, studyUnit.id(), 1);
                })
                .toList();
        if (ids.isEmpty()) {
            logger.info(
                    "None of the {} requested study unit id(s) exist in Colectica: nothing to deprecate",
                    studyUnitIds.size());
            return;
        }
        colecticaClient.updateItemState(new UpdateItemStateRequest(ids, true, true));
        logger.info("Deprecated {} study unit(s) from Colectica", ids.size());
    }

    @Override
    public void addPhysicalInstance(Ddi4StudyUnit studyUnit, Reference physicalInstanceReference) {
        logger.info(
                "Linking physical instance piId={} to study unit id={}",
                physicalInstanceReference.id(),
                studyUnit.id());
        List<Reference> refs = new ArrayList<>(
                studyUnit.physicalInstanceReferences() != null ? studyUnit.physicalInstanceReferences() : List.of());
        refs.add(physicalInstanceReference);
        Ddi4StudyUnit updated = new Ddi4StudyUnit(
                Ddi4StudyUnit.TYPE_NAME,
                studyUnit.versionDate(),
                studyUnit.urn(),
                studyUnit.agency(),
                studyUnit.id(),
                studyUnit.version(),
                studyUnit.citation(),
                studyUnit.operationIri(),
                refs,
                studyUnit.logicalProductReferences());
        createOrUpdate(updated);
    }

    @Override
    public void createOrUpdate(Ddi4StudyUnit studyUnit) {
        logger.info(
                "Creating/updating study unit in Colectica: id={}, agency={}, urn={}",
                studyUnit.id(),
                studyUnit.agency(),
                studyUnit.urn());
        try {
            createOrUpdateItem(instanceConfiguration.itemTypes().get(ColecticaItemTypes.STUDY_UNIT), studyUnit);
            logger.info("Study unit successfully sent to Colectica: id={}", studyUnit.id());
        } catch (RuntimeException e) {
            logger.error("Unexpected error creating study unit in Colectica: id={}", studyUnit.id(), e);
            throw e;
        } catch (Exception e) {
            logger.error("Unexpected error creating study unit in Colectica: id={}", studyUnit.id(), e);
            throw new RuntimeException("Failed to create study unit: " + studyUnit.id(), e);
        }
        refreshStudyUnitsByOperationCache(studyUnit);
    }

    /**
     * L'étude vient d'être écrite : le cache opération → StudyUnits est recalculé tout de suite, sans
     * quoi une opération créée après son calcul n'aurait aucune étude (ni bouton de création de
     * fichier sur sa fiche) jusqu'au prochain démarrage. Synchrone, pour que la fiche relue juste
     * après l'enregistrement la voie ; un échec n'annule pas l'écriture, le cache précédent reste servi.
     */
    private void refreshStudyUnitsByOperationCache(Ddi4StudyUnit studyUnit) {
        try {
            ddiRepository.refreshStudyUnitsByOperationCache();
        } catch (RuntimeException e) {
            logger.warn(
                    "StudyUnits by operation cache refresh failed after writing study unit {}: {}",
                    studyUnit.id(),
                    e.getMessage());
        }
    }
}
