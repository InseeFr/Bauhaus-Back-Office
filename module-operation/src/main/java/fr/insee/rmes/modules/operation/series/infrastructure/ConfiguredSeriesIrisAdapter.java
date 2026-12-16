package fr.insee.rmes.modules.operation.series.infrastructure;

import fr.insee.rmes.PropertiesKeys;
import fr.insee.rmes.modules.operation.series.domain.port.serverside.SeriesIrisPort;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ConfiguredSeriesIrisAdapter implements SeriesIrisPort {

    private final String publicationBaseUri;
    private final String gestionBaseUri;
    private final String seriesBaseUri;

    public ConfiguredSeriesIrisAdapter(
            @Value("${" + PropertiesKeys.BASE_URI_PUBLICATION + "}") String publicationBaseUri,
            @Value("${" + PropertiesKeys.BASE_URI_GESTION + "}") String gestionBaseUri,
            @Value("${" + PropertiesKeys.OP_SERIES_BASE_URI + "}") String seriesBaseUri) {
        this.publicationBaseUri = publicationBaseUri;
        this.gestionBaseUri = gestionBaseUri;
        this.seriesBaseUri = seriesBaseUri;
    }

    @Override
    public List<String> irisOf(String seriesId) {
        String path = seriesBaseUri + "/" + seriesId;
        return List.of(publicationBaseUri + path, gestionBaseUri + path);
    }
}
