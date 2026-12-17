package fr.insee.rmes.modules.classifications.nomenclatures.domain;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItem;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItemDetail;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItemNotes;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.Narrower;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassificationItem;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationItemsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.serverside.ClassificationItemsRepository;
import java.util.List;

public class DomainClassificationItemsService implements ClassificationItemsService {

    private final ClassificationItemsRepository repository;

    public DomainClassificationItemsService(ClassificationItemsRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<PartialClassificationItem> getItems(String classificationId) throws RmesException {
        return repository.getItems(classificationId);
    }

    @Override
    public ClassificationItemDetail getItem(String classificationId, String itemId) throws RmesException {
        return repository.getItem(classificationId, itemId);
    }

    @Override
    public ClassificationItemNotes getItemNotes(String classificationId, String itemId, int conceptVersion)
            throws RmesException {
        return repository.getItemNotes(classificationId, itemId, conceptVersion);
    }

    @Override
    public List<Narrower> getItemNarrowers(String classificationId, String itemId) throws RmesException {
        return repository.getItemNarrowers(classificationId, itemId);
    }

    @Override
    public void updateItem(String classificationId, ClassificationItem item) throws RmesException {
        repository.updateItem(classificationId, item);
    }
}
