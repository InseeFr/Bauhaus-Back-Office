package fr.insee.rmes.modules.operations.legacy.services;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.graphdb.QueryUtils;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfService;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.operations.legacy.model.documentations.Documentation;
import fr.insee.rmes.modules.operations.legacy.model.documentations.MSD;
import fr.insee.rmes.modules.operations.legacy.services.documentations.LegacyDocumentationRepository;
import fr.insee.rmes.modules.operations.msd.domain.port.serverside.DocumentationRepository;
import fr.insee.rmes.modules.operations.msd.infrastructure.graphdb.DocumentationQueries;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.IdGenerator;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

@Service
public class OperationsDocumentationsImpl extends RdfService implements OperationsDocumentationsService {

    static final Logger logger = LoggerFactory.getLogger(OperationsDocumentationsImpl.class);

    private final org.springframework.core.io.Resource simsDefaultValue;

    private final LegacyDocumentationRepository legacyDocumentationRepository;

    private final OperationsParentRepository operationsParentRepository;

    private final DocumentationRepository documentationRepository;

    private final DocumentationQueries documentationQueries;

    public OperationsDocumentationsImpl(
            RepositoryGestion repoGestion,
            IdGenerator idGenerator,
            RepositoryPublication repositoryPublication,
            ResourcePublisher resourcePublisher,
            @Value("classpath:bauhaus-sims.json") org.springframework.core.io.Resource simsDefaultValue,
            LegacyDocumentationRepository legacyDocumentationRepository,
            OperationsParentRepository operationsParentRepository,
            DocumentationRepository documentationRepository,
            DocumentationQueries documentationQueries) {
        super(repoGestion, idGenerator, repositoryPublication, resourcePublisher);
        this.simsDefaultValue = simsDefaultValue;
        this.legacyDocumentationRepository = legacyDocumentationRepository;
        this.operationsParentRepository = operationsParentRepository;
        this.documentationRepository = documentationRepository;
        this.documentationQueries = documentationQueries;
    }

    /***************************************************************************************************
     * DOCUMENTATION
     * @throws RmesException
     *****************************************************************************************************/
    @Override
    public String getMSDJson() throws RmesException {
        String resQuery =
                repoGestion.getResponseAsArray(documentationQueries.msdQuery()).toString();
        return QueryUtils.correctEmptyGroupConcat(resQuery);
    }

    @Override
    public String getMetadataReportDefaultValue() throws IOException {
        try (InputStream is = this.simsDefaultValue.getInputStream()) {
            return StreamUtils.copyToString(is, Charset.defaultCharset());
        }
    }

    @Override
    public MSD getMSD() throws RmesException {
        return legacyDocumentationRepository.getMSD();
    }

    @Override
    public String getMetadataReport(String id) throws RmesException {
        JSONObject documentation = legacyDocumentationRepository.getDocumentationByIdSims(id);
        return documentation.toString();
    }

    @Override
    public Documentation getFullSimsForXml(String id) throws RmesException {
        return legacyDocumentationRepository.getFullSimsForXml(id);
    }

    @Override
    public String getFullSimsForJson(String id) throws RmesException {
        return legacyDocumentationRepository.getFullSimsForJson(id).toString();
    }

    @Override
    public String getMetadataReportOwner(String id) throws RmesException {
        return operationsParentRepository.getDocumentationOwnersByIdSims(id);
    }

    /**
     * CREATE
     */
    @Override
    public String createMetadataReport(Documentation sims) throws RmesException {
        return legacyDocumentationRepository.setMetadataReport(null, sims, true);
    }

    /**
     * UPDATE
     */
    @Override
    public void setMetadataReport(String id, Documentation sims) throws RmesException {
        legacyDocumentationRepository.setMetadataReport(id, sims, false);
    }

    /**
     * DELETE
     */
    @Override
    public void deleteMetadataReport(String id) throws RmesException {
        legacyDocumentationRepository.deleteMetadataReport(id);
    }

    /**
     * PUBLISH
     */
    @Override
    public void publishMetadataReport(String id) throws RmesException {
        legacyDocumentationRepository.publishMetadataReport(id);
    }
}
