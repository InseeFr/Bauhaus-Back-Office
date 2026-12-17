package fr.insee.rmes.modules.classifications.nomenclatures.domain.port.serverside;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItem;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItemDetail;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItemNotes;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.Narrower;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassificationItem;
import fr.insee.rmes.modules.commons.hexagonal.ServerSidePort;
import java.util.List;

@ServerSidePort
public interface ClassificationItemsRepository {
    List<PartialClassificationItem> getItems(String classificationId) throws RmesException;

    ClassificationItemDetail getItem(String classificationId, String itemId) throws RmesException;

    ClassificationItemNotes getItemNotes(String classificationId, String itemId, int conceptVersion)
            throws RmesException;

    List<Narrower> getItemNarrowers(String classificationId, String itemId) throws RmesException;

    void updateItem(String classificationId, ClassificationItem item) throws RmesException;
}
