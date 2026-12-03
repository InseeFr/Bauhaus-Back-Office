package fr.insee.rmes.modules.classifications.series.domain.port.serverside;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.series.domain.model.ClassificationSeries;
import fr.insee.rmes.modules.classifications.series.domain.model.ClassificationSeriesMember;
import fr.insee.rmes.modules.classifications.series.domain.model.PartialClassificationSeries;
import fr.insee.rmes.modules.commons.hexagonal.ServerSidePort;
import java.util.List;

@ServerSidePort
public interface ClassificationSeriesRepository {
    List<PartialClassificationSeries> getSeries() throws RmesException;

    ClassificationSeries getOneSeries(String id) throws RmesException;

    List<ClassificationSeriesMember> getSeriesMembers(String id) throws RmesException;
}
