package fr.insee.rmes.modules.classifications.nomenclatures.domain;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.exceptions.ClassificationAlreadyPublishedException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.exceptions.ClassificationNotFoundException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.Classification;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationDetail;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassification;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.serverside.ClassificationsRepository;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import java.util.List;

public class DomainClassificationsService implements ClassificationsService {

    private final ClassificationsRepository repository;

    public DomainClassificationsService(ClassificationsRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<PartialClassification> getClassifications() throws RmesException {
        return repository.getClassifications();
    }

    @Override
    public ClassificationDetail getClassification(String id) throws RmesException {
        return repository.getClassification(id);
    }

    @Override
    public void updateClassification(Classification classification) throws RmesException {
        repository.updateClassification(classification);
    }

    @Override
    public void publishClassification(String id)
            throws RmesException, ClassificationNotFoundException, ClassificationAlreadyPublishedException {
        if (!repository.exists(id)) {
            throw new ClassificationNotFoundException(id);
        }
        if (repository.getValidationStatus(id) == ValidationStatus.VALIDATED) {
            throw new ClassificationAlreadyPublishedException(id);
        }
        repository.publish(id);
    }
}
