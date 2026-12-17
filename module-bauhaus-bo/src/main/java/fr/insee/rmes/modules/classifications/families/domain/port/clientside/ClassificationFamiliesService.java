package fr.insee.rmes.modules.classifications.families.domain.port.clientside;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.families.domain.model.ClassificationFamily;
import fr.insee.rmes.modules.classifications.families.domain.model.ClassificationFamilyMember;
import fr.insee.rmes.modules.classifications.families.domain.model.PartialClassificationFamily;
import fr.insee.rmes.modules.commons.hexagonal.ClientSidePort;
import java.util.List;

@ClientSidePort
public interface ClassificationFamiliesService {
    List<PartialClassificationFamily> getFamilies() throws RmesException;

    ClassificationFamily getFamily(String id) throws RmesException;

    List<ClassificationFamilyMember> getFamilyMembers(String id) throws RmesException;
}
