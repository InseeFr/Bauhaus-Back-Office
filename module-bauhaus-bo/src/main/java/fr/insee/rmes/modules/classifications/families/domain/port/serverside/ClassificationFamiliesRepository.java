package fr.insee.rmes.modules.classifications.families.domain.port.serverside;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.families.domain.model.ClassificationFamily;
import fr.insee.rmes.modules.classifications.families.domain.model.ClassificationFamilyMember;
import fr.insee.rmes.modules.classifications.families.domain.model.PartialClassificationFamily;
import fr.insee.rmes.modules.commons.hexagonal.ServerSidePort;
import java.util.List;

@ServerSidePort
public interface ClassificationFamiliesRepository {
    List<PartialClassificationFamily> getFamilies() throws RmesException;

    ClassificationFamily getFamily(String id) throws RmesException;

    List<ClassificationFamilyMember> getFamilyMembers(String id) throws RmesException;
}
