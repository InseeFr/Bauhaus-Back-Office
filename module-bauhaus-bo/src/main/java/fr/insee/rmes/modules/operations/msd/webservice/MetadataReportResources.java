package fr.insee.rmes.modules.operations.msd.webservice;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.CodedRmesException;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.ErrorCodes;
import fr.insee.rmes.exceptions.RmesBadRequestException;
import fr.insee.rmes.modules.commons.configuration.ConditionalOnModule;
import fr.insee.rmes.modules.commons.configuration.swagger.model.Accept;
import fr.insee.rmes.modules.commons.domain.GenericInternalServerException;
import fr.insee.rmes.modules.operations.legacy.model.documentations.Documentation;
import fr.insee.rmes.modules.operations.legacy.services.OperationsDocumentationsService;
import fr.insee.rmes.modules.operations.legacy.services.OperationsService;
import fr.insee.rmes.modules.operations.msd.domain.NotFoundAttributeException;
import fr.insee.rmes.modules.operations.msd.domain.OperationDocumentationRubricWithoutRangeException;
import fr.insee.rmes.modules.operations.msd.domain.model.DocumentationAttribute;
import fr.insee.rmes.modules.operations.msd.domain.model.ExportedFile;
import fr.insee.rmes.modules.operations.msd.domain.model.commands.MetadataExportRequest;
import fr.insee.rmes.modules.operations.msd.domain.model.commands.SourcesExportRequest;
import fr.insee.rmes.modules.operations.msd.domain.port.clientside.DocumentationExportService;
import fr.insee.rmes.modules.operations.msd.domain.port.clientside.DocumentationService;
import fr.insee.rmes.modules.operations.msd.webservice.response.DocumentationAttributeResponse;
import fr.insee.rmes.modules.operations.msd.webservice.response.MetadataReportExportSizeResponse;
import fr.insee.rmes.modules.users.domain.model.RBAC;
import fr.insee.rmes.modules.users.webservice.HasAccess;
import fr.insee.rmes.utils.HttpUtils;
import fr.insee.rmes.utils.XMLUtils;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Qualifier("Report")
@RestController
@RequestMapping("/operations")
@ConditionalOnModule("operations")
public class MetadataReportResources {

    public static final String SIMS_CREATION_FAILED = "SIMS_CREATION_FAILED";

    protected final OperationsService operationsService;

    protected final OperationsDocumentationsService documentationsService;

    protected final DocumentationService documentationService;

    protected final DocumentationExportService documentationExportService;

    public MetadataReportResources(
            OperationsService operationsService,
            OperationsDocumentationsService documentationsService,
            DocumentationService documentationService,
            DocumentationExportService documentationExportService) {
        this.operationsService = operationsService;
        this.documentationsService = documentationsService;
        this.documentationService = documentationService;
        this.documentationExportService = documentationExportService;
    }

    @HasAccess(module = RBAC.Module.OPERATION_SIMS, privilege = RBAC.Privilege.READ)
    @GetMapping(
            value = "/metadataStructureDefinition",
            produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public ResponseEntity<Object> getMSD(@RequestHeader(required = false) String accept) throws RmesException {
        Accept acceptHeader = Accept.fromMediaType(accept);
        return switch (acceptHeader) {
            case XML -> {
                var msd = documentationsService.getMSD();
                yield ResponseEntity.ok(XMLUtils.produceResponse(msd, String.valueOf(accept)));
            }
            case JSON -> {
                var jsonResultat = documentationsService.getMSDJson();
                yield ResponseEntity.ok(jsonResultat);
            }
        };
    }

    @HasAccess(module = RBAC.Module.OPERATION_SIMS, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/metadataAttribute/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public DocumentationAttribute getMetadataAttribute(@PathVariable(Constants.ID) String id)
            throws RmesException, NotFoundAttributeException, GenericInternalServerException,
                    OperationDocumentationRubricWithoutRangeException {
        return documentationService.getMetadataAttribute(id);
    }

    @HasAccess(module = RBAC.Module.OPERATION_SIMS, privilege = RBAC.Privilege.READ)
    @GetMapping(
            value = "/metadataAttributes",
            produces = {MediaType.APPLICATION_JSON_VALUE, "application/hal+json"})
    public ResponseEntity<List<DocumentationAttributeResponse>> getMetadataAttributes()
            throws RmesException, GenericInternalServerException, OperationDocumentationRubricWithoutRangeException {
        List<DocumentationAttribute> attributes = documentationService.getMetadataAttributes();

        List<DocumentationAttributeResponse> responses = attributes.stream()
                .map(attribute -> {
                    var response = DocumentationAttributeResponse.fromDomain(attribute);
                    response.add(linkTo(MetadataReportResources.class)
                            .slash("metadataAttribute")
                            .slash(attribute.id())
                            .withSelfRel());
                    return response;
                })
                .toList();

        return ResponseEntity.ok()
                .contentType(org.springframework.hateoas.MediaTypes.HAL_JSON)
                .body(responses);
    }

    @HasAccess(module = RBAC.Module.OPERATION_SIMS, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/metadataReport/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> getMetadataReport(@PathVariable(Constants.ID) String id) throws RmesException {
        String metadataReport = documentationsService.getMetadataReport(id);
        return ResponseEntity.ok(metadataReport);
    }

    @HasAccess(module = RBAC.Module.OPERATION_SIMS, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/metadataReport/default", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> getMetadataReportDefaultValue() throws IOException {
        return ResponseEntity.ok(documentationsService.getMetadataReportDefaultValue());
    }

    @HasAccess(module = RBAC.Module.OPERATION_SIMS, privilege = RBAC.Privilege.READ)
    @GetMapping(
            value = "/metadataReport/fullSims/{id}",
            produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    public ResponseEntity<Object> getFullSims(
            @PathVariable(Constants.ID) String id, @RequestHeader(required = false) String accept)
            throws RmesException {
        Accept acceptHeader = Accept.fromMediaType(accept);
        return switch (acceptHeader) {
            case XML -> {
                var documentation = documentationsService.getFullSimsForXml(id);
                yield ResponseEntity.ok(XMLUtils.produceResponse(documentation, accept));
            }
            case JSON -> {
                var jsonResultat = documentationsService.getFullSimsForJson(id);
                yield ResponseEntity.ok(jsonResultat);
            }
        };
    }

    @HasAccess(module = RBAC.Module.OPERATION_SIMS, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/metadataReport/Owner/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> getMetadataReportOwner(@PathVariable(Constants.ID) String id) throws RmesException {
        String metadataReportOwner = documentationsService.getMetadataReportOwner(id);
        return ResponseEntity.status(HttpStatus.OK).body(metadataReportOwner);
    }

    /**
     * Un rapport hérite les propriétaires de sa cible (série, série parente d'une opération, ou
     * indicateur) : c'est sur eux que porte le contrôle par timbre. Un rapport sans cible est refusé.
     */
    @PreAuthorize("#sims.idTarget != null"
            + " and @propertiesAccessPrivilegesChecker.hasCreateAccessUnder('OPERATION_SIMS',"
            + " T(fr.insee.rmes.modules.operations.msd.webservice.MetadataReportTarget).parentModule(#sims),"
            + " #sims.idTarget, authentication.principal)")
    @PostMapping(value = "/metadataReport", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> setMetadataReport(@Valid @RequestBody Documentation sims) throws RmesException {
        String id = documentationsService.createMetadataReport(sims);
        if (id == null) {
            throw new CodedRmesException(
                    HttpStatus.INTERNAL_SERVER_ERROR.value(),
                    SIMS_CREATION_FAILED,
                    "The report could not be created.",
                    null);
        }
        return ResponseEntity.status(HttpStatus.OK).body(id);
    }

    @HasAccess(module = RBAC.Module.OPERATION_SIMS, privilege = RBAC.Privilege.UPDATE)
    @PutMapping(value = "/metadataReport/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> setMetadataReportById(
            @PathVariable(Constants.ID) String id, @Valid @RequestBody Documentation sims) throws RmesException {
        documentationsService.setMetadataReport(id, sims);
        return ResponseEntity.noContent().build();
    }

    @HasAccess(module = RBAC.Module.OPERATION_SIMS, privilege = RBAC.Privilege.DELETE)
    @DeleteMapping("/metadataReport/{id}")
    public ResponseEntity<Void> deleteMetadataReportById(@PathVariable(Constants.ID) String id) throws RmesException {
        documentationsService.deleteMetadataReport(id);
        return ResponseEntity.ok().build();
    }

    @HasAccess(module = RBAC.Module.OPERATION_SIMS, privilege = RBAC.Privilege.PUBLISH)
    @PutMapping(value = "/metadataReport/{id}/validate", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> setSimsValidation(@PathVariable(Constants.ID) String id) throws RmesException {
        documentationsService.publishMetadataReport(id);
        return ResponseEntity.status(HttpStatus.OK).body(id);
    }

    @HasAccess(module = RBAC.Module.OPERATION_SIMS, privilege = RBAC.Privilege.READ)
    @GetMapping(
            value = "/metadataReport/export/{id}",
            produces = {MediaType.APPLICATION_OCTET_STREAM_VALUE, "application/vnd.oasis.opendocument.text"})
    public ResponseEntity<Resource> getSimsExport(
            @PathVariable(Constants.ID) String id,
            @RequestParam(name = "emptyMas", defaultValue = "true") boolean includeEmptyMas,
            @RequestParam(name = "lg1", defaultValue = "true") boolean lg1,
            @RequestParam(name = "lg2", defaultValue = "true") boolean lg2,
            @RequestParam(name = "document", defaultValue = "true") boolean document)
            throws RmesException {
        if (!lg1 && !lg2) {
            throw new RmesBadRequestException(
                    ErrorCodes.SIMS_EXPORT_WITHOUT_LANGUAGE,
                    "at least one language must be selected for export",
                    "in export of sims: " + id);
        }
        ExportedFile exported = documentationExportService.exportMetadataReport(
                new MetadataExportRequest(id, includeEmptyMas, lg1, lg2, document));
        return toResponse(exported);
    }

    @HasAccess(module = RBAC.Module.OPERATION_SIMS, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/metadataReport/export-size/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public MetadataReportExportSizeResponse estimateSimsExportSize(
            @PathVariable(Constants.ID) String id,
            @RequestParam(name = "emptyMas", defaultValue = "true") boolean includeEmptyMas,
            @RequestParam(name = "lg1", defaultValue = "true") boolean lg1,
            @RequestParam(name = "lg2", defaultValue = "true") boolean lg2,
            @RequestParam(name = "document", defaultValue = "true") boolean document)
            throws GenericInternalServerException {
        return MetadataReportExportSizeResponse.fromDomain(documentationExportService.estimateExportSize(
                new MetadataExportRequest(id, includeEmptyMas, lg1, lg2, document)));
    }

    @HasAccess(module = RBAC.Module.OPERATION_SIMS, privilege = RBAC.Privilege.READ)
    @GetMapping(
            value = "/metadataReport/export/label/{id}",
            produces = {MediaType.APPLICATION_OCTET_STREAM_VALUE, "application/vnd.oasis.opendocument.text"})
    public ResponseEntity<Resource> getSimsExportForLabel(@PathVariable(Constants.ID) String id) throws RmesException {
        ExportedFile exported = documentationExportService.exportMetadataReportForLabel(id);
        return toResponse(exported);
    }

    @HasAccess(module = RBAC.Module.OPERATION_SIMS, privilege = RBAC.Privilege.READ)
    @GetMapping(
            value = "/metadataReport/export/{id}/tempFiles",
            produces = {MediaType.APPLICATION_OCTET_STREAM_VALUE, "application/vnd.oasis.opendocument.text"})
    public ResponseEntity<Resource> getSimsExportFiles(
            @PathVariable(Constants.ID) String id,
            @RequestParam(name = "emptyMas", defaultValue = "true") boolean includeEmptyMas,
            @RequestParam(name = "lg1", defaultValue = "true") boolean lg1,
            @RequestParam(name = "lg2", defaultValue = "true") boolean lg2)
            throws RmesException {
        ExportedFile exported = documentationExportService.exportMetadataReportSources(
                new SourcesExportRequest(id, includeEmptyMas, lg1, lg2));
        return toResponse(exported);
    }

    private static ResponseEntity<Resource> toResponse(ExportedFile file) throws RmesException {
        HttpHeaders headers = HttpUtils.generateHttpHeaders(file.filename(), file.extension());
        if (!file.missingDocuments().isEmpty()) {
            headers.set("X-Missing-Documents", String.join(",", file.missingDocuments()));
        }
        try {
            return ResponseEntity.ok()
                    .headers(headers)
                    .contentLength(file.content().contentLength())
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .body(file.content());
        } catch (IOException e) {
            throw new RmesException(
                    HttpStatus.INTERNAL_SERVER_ERROR.value(),
                    e.getMessage(),
                    e.getClass().getSimpleName());
        }
    }
}
