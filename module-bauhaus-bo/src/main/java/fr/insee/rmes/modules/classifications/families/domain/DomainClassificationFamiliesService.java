package fr.insee.rmes.modules.classifications.families.domain;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.families.domain.model.ClassificationFamily;
import fr.insee.rmes.modules.classifications.families.domain.model.ClassificationFamilyMember;
import fr.insee.rmes.modules.classifications.families.domain.model.PartialClassificationFamily;
import fr.insee.rmes.modules.classifications.families.domain.port.clientside.ClassificationFamiliesService;
import fr.insee.rmes.modules.classifications.families.domain.port.serverside.ClassificationFamiliesRepository;
import java.util.List;

public class DomainClassificationFamiliesService implements ClassificationFamiliesService {

    private final ClassificationFamiliesRepository repository;

    public DomainClassificationFamiliesService(ClassificationFamiliesRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<PartialClassificationFamily> getFamilies() throws RmesException {
        return repository.getFamilies();
    }

    @Override
    public ClassificationFamily getFamily(String id) throws RmesException {
        return repository.getFamily(id);
    }

    @Override
    public List<ClassificationFamilyMember> getFamilyMembers(String id) throws RmesException {
        return repository.getFamilyMembers(id);
    }
}
