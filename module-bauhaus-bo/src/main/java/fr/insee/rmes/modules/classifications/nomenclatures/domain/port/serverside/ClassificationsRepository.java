package fr.insee.rmes.modules.classifications.nomenclatures.domain.port.serverside;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.Classification;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationDetail;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassification;
import fr.insee.rmes.modules.commons.hexagonal.ServerSidePort;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import java.util.List;

@ServerSidePort
public interface ClassificationsRepository {
    List<PartialClassification> getClassifications() throws RmesException;

    ClassificationDetail getClassification(String id) throws RmesException;

    void updateClassification(Classification classification) throws RmesException;

    boolean exists(String id) throws RmesException;

    ValidationStatus getValidationStatus(String id) throws RmesException;

    void publish(String id) throws RmesException;
}
