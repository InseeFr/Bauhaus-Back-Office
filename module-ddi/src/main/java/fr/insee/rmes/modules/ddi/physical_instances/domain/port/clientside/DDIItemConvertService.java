package fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside;

import com.fasterxml.jackson.databind.JsonNode;
import fr.insee.rmes.modules.commons.hexagonal.ClientSidePort;

@ClientSidePort
public interface DDIItemConvertService {
    JsonNode convert(String xmlFragment);
}
