package fr.insee.rmes.modules.classifications.series.domain.port.clientside;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.series.domain.model.ClassificationSeries;
import fr.insee.rmes.modules.classifications.series.domain.model.ClassificationSeriesMember;
import fr.insee.rmes.modules.classifications.series.domain.model.PartialClassificationSeries;
import fr.insee.rmes.modules.commons.hexagonal.ClientSidePort;
import java.util.List;

@ClientSidePort
public interface ClassificationSeriesService {
    List<PartialClassificationSeries> getSeries() throws RmesException;

    ClassificationSeries getOneSeries(String id) throws RmesException;

    List<ClassificationSeriesMember> getSeriesMembers(String id) throws RmesException;
}
