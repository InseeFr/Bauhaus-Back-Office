package fr.insee.rmes.modules.operations.operations.webservice;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.commons.configuration.ConditionalOnModule;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausUriBuilder;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIService;
import fr.insee.rmes.modules.operations.legacy.model.Operation;
import fr.insee.rmes.modules.operations.legacy.services.OperationsDocumentationsService;
import fr.insee.rmes.modules.operations.legacy.services.OperationsService;
import fr.insee.rmes.modules.users.domain.model.RBAC;
import fr.insee.rmes.modules.users.webservice.HasAccess;
import fr.insee.rmes.modules.users.webservice.HasCreateAccessUnder;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Qualifier("Operation")
@RestController
@RequestMapping("/operations")
@ConditionalOnModule("operations")
public class OperationsResources {

    protected final OperationsService operationsService;
    protected final OperationsDocumentationsService documentationsService;
    protected final DDIService ddiService;
    protected final BauhausUriBuilder bauhausUriBuilder;

    public OperationsResources(
            OperationsService operationsService,
            OperationsDocumentationsService documentationsService,
            DDIService ddiService,
            BauhausUriBuilder bauhausUriBuilder) {
        this.operationsService = operationsService;
        this.documentationsService = documentationsService;
        this.ddiService = ddiService;
        this.bauhausUriBuilder = bauhausUriBuilder;
    }

    @HasAccess(module = RBAC.Module.OPERATION_OPERATION, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/operations", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<PartialOperationResponse>> getOperations() throws RmesException {
        List<PartialOperationResponse> responses = this.operationsService.getOperations().stream()
                .map(operation -> {
                    var response = PartialOperationResponse.fromDomain(operation);
                    response.add(linkTo(OperationsResources.class)
                            .slash("operation")
                            .slash(operation.id())
                            .withSelfRel());
                    return response;
                })
                .toList();

        return ResponseEntity.ok().contentType(MediaTypes.HAL_JSON).body(responses);
    }

    @HasAccess(module = RBAC.Module.OPERATION_OPERATION, privilege = RBAC.Privilege.READ)
    @GetMapping(
            value = "/operation/{id}",
            produces = {
                MediaType.APPLICATION_JSON_VALUE,
                MediaType.APPLICATION_XML_VALUE,
            })
    public ResponseEntity<Operation> getOperationByID(@PathVariable(Constants.ID) String id) throws RmesException {
        return ResponseEntity.status(HttpStatus.OK).body(operationsService.getOperationById(id));
    }

    @HasAccess(module = RBAC.Module.OPERATION_OPERATION, privilege = RBAC.Privilege.UPDATE)
    @PutMapping(value = "/operation/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> setOperationById(
            @PathVariable(Constants.ID) String id, @Valid @RequestBody OperationRequest body) throws RmesException {
        operationsService.setOperation(id, body.toCommand());
        return ResponseEntity.noContent().build();
    }

    @HasCreateAccessUnder(
            module = RBAC.Module.OPERATION_OPERATION,
            parentModule = RBAC.Module.OPERATION_SERIES,
            parentId = "#body.series().id()")
    @PostMapping(value = "/operation", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> createOperation(@Valid @RequestBody OperationCreationRequest body)
            throws RmesException {
        String id = operationsService.createOperation(body.toCommand());
        return ResponseEntity.status(HttpStatus.OK).body(id);
    }

    @HasAccess(module = RBAC.Module.OPERATION_OPERATION, privilege = RBAC.Privilege.PUBLISH)
    @PutMapping(value = "/operation/{id}/validate", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> setOperationValidation(@PathVariable(Constants.ID) String id) throws RmesException {
        operationsService.setOperationValidation(id);
        return ResponseEntity.status(HttpStatus.OK).body(id);
    }
}
