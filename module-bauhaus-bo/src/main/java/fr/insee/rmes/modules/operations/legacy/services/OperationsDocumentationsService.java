package fr.insee.rmes.modules.operations.legacy.services;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.operations.legacy.model.documentations.Documentation;
import fr.insee.rmes.modules.operations.legacy.model.documentations.MSD;
import java.io.IOException;

public interface OperationsDocumentationsService {

    /******************************************************************************************
     * DOCUMENTATION
     * *******************************************************************************************/
    MSD getMSD() throws RmesException;

    String getMetadataReport(String id) throws RmesException;

    Documentation getFullSimsForXml(String id) throws RmesException;

    String getFullSimsForJson(String id) throws RmesException;

    String createMetadataReport(Documentation sims) throws RmesException;

    void setMetadataReport(String id, Documentation sims) throws RmesException;

    void publishMetadataReport(String id) throws RmesException;

    String getMetadataReportOwner(String id) throws RmesException;

    String getMSDJson() throws RmesException;

    String getMetadataReportDefaultValue() throws IOException;

    void deleteMetadataReport(String id) throws RmesException;
}
