package fr.insee.rmes.modules.operations.msd.domain;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.commons.domain.GenericInternalServerException;
import fr.insee.rmes.modules.operations.msd.domain.model.ExportGoal;
import fr.insee.rmes.modules.operations.msd.domain.model.ExportedFile;
import fr.insee.rmes.modules.operations.msd.domain.model.MetadataReportExportSize;
import fr.insee.rmes.modules.operations.msd.domain.model.commands.MetadataExportRequest;
import fr.insee.rmes.modules.operations.msd.domain.model.commands.SourcesExportRequest;
import fr.insee.rmes.modules.operations.msd.domain.port.clientside.DocumentationExportService;
import fr.insee.rmes.modules.operations.msd.domain.port.serverside.DocumentationExportGateway;
import fr.insee.rmes.modules.operations.msd.domain.port.serverside.DocumentationRepository;

public class DomainDocumentationExportService implements DocumentationExportService {

    private final DocumentationExportGateway gateway;
    private final DocumentationRepository repository;

    public DomainDocumentationExportService(DocumentationExportGateway gateway, DocumentationRepository repository) {
        this.gateway = gateway;
        this.repository = repository;
    }

    @Override
    public ExportedFile exportMetadataReport(MetadataExportRequest request) throws RmesException {
        return gateway.exportMetadataReport(request, ExportGoal.RMES);
    }

    @Override
    public ExportedFile exportMetadataReportForLabel(String id) throws RmesException {
        return gateway.exportMetadataReport(
                new MetadataExportRequest(id, true, true, false, false), ExportGoal.COMITE_LABEL);
    }

    @Override
    public ExportedFile exportMetadataReportSources(SourcesExportRequest request) throws RmesException {
        return gateway.exportMetadataReportSources(request);
    }

    @Override
    public MetadataReportExportSize estimateExportSize(MetadataExportRequest request)
            throws GenericInternalServerException {
        return MetadataReportExportSize.estimate(repository.getVolume(request.id()), request);
    }
}
