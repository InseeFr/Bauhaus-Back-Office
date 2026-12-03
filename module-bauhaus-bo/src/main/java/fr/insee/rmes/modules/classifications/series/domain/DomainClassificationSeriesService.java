package fr.insee.rmes.modules.classifications.series.domain;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.series.domain.model.ClassificationSeries;
import fr.insee.rmes.modules.classifications.series.domain.model.ClassificationSeriesMember;
import fr.insee.rmes.modules.classifications.series.domain.model.PartialClassificationSeries;
import fr.insee.rmes.modules.classifications.series.domain.port.clientside.ClassificationSeriesService;
import fr.insee.rmes.modules.classifications.series.domain.port.serverside.ClassificationSeriesRepository;
import java.util.List;

public class DomainClassificationSeriesService implements ClassificationSeriesService {

    private final ClassificationSeriesRepository repository;

    public DomainClassificationSeriesService(ClassificationSeriesRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<PartialClassificationSeries> getSeries() throws RmesException {
        return repository.getSeries();
    }

    @Override
    public ClassificationSeries getOneSeries(String id) throws RmesException {
        return repository.getOneSeries(id);
    }

    @Override
    public List<ClassificationSeriesMember> getSeriesMembers(String id) throws RmesException {
        return repository.getSeriesMembers(id);
    }
}
