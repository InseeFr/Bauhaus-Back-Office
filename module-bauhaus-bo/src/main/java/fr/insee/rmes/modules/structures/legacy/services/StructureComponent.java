package fr.insee.rmes.modules.structures.legacy.services;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.structures.structures.domain.model.PartialStructureComponent;
import java.util.List;

public interface StructureComponent {
    String getComponentsForSearch() throws RmesException;

    List<PartialStructureComponent> getComponents() throws RmesException;

    String getComponent(String id) throws RmesException;

    String updateComponent(String componentId, String body) throws RmesException;

    String createComponent(String body) throws RmesException;

    void deleteComponent(String id) throws RmesException;

    String publishComponent(String id) throws RmesException;

    String getAttributes() throws RmesException;
}
