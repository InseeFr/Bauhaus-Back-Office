package fr.insee.rmes.modules.classifications.nomenclatures.domain.port.serverside;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationLevel;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationLevelMember;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassificationLevel;
import fr.insee.rmes.modules.commons.hexagonal.ServerSidePort;
import java.util.List;

@ServerSidePort
public interface ClassificationLevelsRepository {
    List<PartialClassificationLevel> getLevels(String classificationId) throws RmesException;

    ClassificationLevel getLevel(String classificationId, String levelId) throws RmesException;

    List<ClassificationLevelMember> getLevelMembers(String classificationId, String levelId) throws RmesException;
}
