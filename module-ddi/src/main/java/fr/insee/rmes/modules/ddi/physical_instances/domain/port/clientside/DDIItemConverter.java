package fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside;

import com.fasterxml.jackson.databind.JsonNode;
import fr.insee.rmes.modules.commons.hexagonal.ClientSidePort;

@ClientSidePort
public interface DDIItemConverter {
    boolean supports(String xmlRootElementLocalName);

    JsonNode convert(String xmlFragment);
}
