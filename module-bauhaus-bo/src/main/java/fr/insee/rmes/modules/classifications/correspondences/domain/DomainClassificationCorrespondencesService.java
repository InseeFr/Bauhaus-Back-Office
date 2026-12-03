package fr.insee.rmes.modules.classifications.correspondences.domain;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.Correspondence;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.CorrespondenceAssociation;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.CorrespondenceAssociationSummary;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.PartialCorrespondence;
import fr.insee.rmes.modules.classifications.correspondences.domain.port.clientside.ClassificationCorrespondencesService;
import fr.insee.rmes.modules.classifications.correspondences.domain.port.serverside.ClassificationCorrespondencesRepository;
import java.util.List;

public class DomainClassificationCorrespondencesService implements ClassificationCorrespondencesService {

    private final ClassificationCorrespondencesRepository repository;

    public DomainClassificationCorrespondencesService(ClassificationCorrespondencesRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<PartialCorrespondence> getCorrespondences() throws RmesException {
        return repository.getCorrespondences();
    }

    @Override
    public Correspondence getCorrespondence(String id) throws RmesException {
        return repository.getCorrespondence(id);
    }

    @Override
    public List<CorrespondenceAssociationSummary> getCorrespondenceAssociations(String id) throws RmesException {
        return repository.getCorrespondenceAssociations(id);
    }

    @Override
    public CorrespondenceAssociation getCorrespondenceAssociation(String correspondenceId, String associationId)
            throws RmesException {
        return repository.getCorrespondenceAssociation(correspondenceId, associationId);
    }
}
