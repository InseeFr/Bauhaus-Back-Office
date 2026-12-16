package fr.insee.rmes.modules.operation.series.domain.port.serverside;

import fr.insee.rmes.modules.commons.hexagonal.ServerSidePort;
import java.util.List;

@ServerSidePort
public interface SeriesIrisPort {

    List<String> irisOf(String seriesId);
}
