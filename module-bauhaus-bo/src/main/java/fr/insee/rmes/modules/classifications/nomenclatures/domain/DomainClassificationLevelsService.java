package fr.insee.rmes.modules.classifications.nomenclatures.domain;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationLevel;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationLevelMember;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassificationLevel;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationLevelsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.serverside.ClassificationLevelsRepository;
import java.util.List;

public class DomainClassificationLevelsService implements ClassificationLevelsService {

    private final ClassificationLevelsRepository repository;

    public DomainClassificationLevelsService(ClassificationLevelsRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<PartialClassificationLevel> getLevels(String classificationId) throws RmesException {
        return repository.getLevels(classificationId);
    }

    @Override
    public ClassificationLevel getLevel(String classificationId, String levelId) throws RmesException {
        return repository.getLevel(classificationId, levelId);
    }

    @Override
    public List<ClassificationLevelMember> getLevelMembers(String classificationId, String levelId)
            throws RmesException {
        return repository.getLevelMembers(classificationId, levelId);
    }
}
