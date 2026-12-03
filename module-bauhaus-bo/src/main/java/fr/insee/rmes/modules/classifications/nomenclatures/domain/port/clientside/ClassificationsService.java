package fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.exceptions.ClassificationAlreadyPublishedException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.exceptions.ClassificationNotFoundException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.Classification;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationDetail;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassification;
import fr.insee.rmes.modules.commons.hexagonal.ClientSidePort;
import java.util.List;

@ClientSidePort
public interface ClassificationsService {
    List<PartialClassification> getClassifications() throws RmesException;

    ClassificationDetail getClassification(String id) throws RmesException;

    void updateClassification(Classification classification) throws RmesException;

    void publishClassification(String id)
            throws RmesException, ClassificationNotFoundException, ClassificationAlreadyPublishedException;
}
