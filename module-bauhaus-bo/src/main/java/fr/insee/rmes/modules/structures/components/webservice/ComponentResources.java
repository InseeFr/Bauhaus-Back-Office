package fr.insee.rmes.modules.structures.components.webservice;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.commons.configuration.ConditionalOnModule;
import fr.insee.rmes.modules.structures.legacy.services.StructureComponent;
import fr.insee.rmes.modules.structures.legacy.services.StructureService;
import fr.insee.rmes.modules.users.domain.model.RBAC;
import fr.insee.rmes.modules.users.webservice.HasAccess;
import fr.insee.rmes.modules.users.webservice.HasCreateAccess;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.apache.http.HttpStatus;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/structures/components")
@ConditionalOnModule("structures")
public class ComponentResources {

    final StructureService structureService;

    final StructureComponent structureComponentService;

    public ComponentResources(StructureService structureService, StructureComponent structureComponentService) {
        this.structureService = structureService;
        this.structureComponentService = structureComponentService;
    }

    @HasAccess(module = RBAC.Module.STRUCTURE_COMPONENT, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/search", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> getComponentsForSearch() throws RmesException {
        String components = structureComponentService.getComponentsForSearch();
        return ResponseEntity.status(HttpStatus.SC_OK).body(components);
    }

    @HasAccess(module = RBAC.Module.STRUCTURE_COMPONENT, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/attributes", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> getAttributes() throws RmesException {
        String attributes = structureComponentService.getAttributes();
        return ResponseEntity.status(HttpStatus.SC_OK).body(attributes);
    }

    @HasAccess(module = RBAC.Module.STRUCTURE_COMPONENT, privilege = RBAC.Privilege.READ)
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<PartialStructureComponentResponse>> getComponents() throws RmesException {
        List<PartialStructureComponentResponse> responses = this.structureComponentService.getComponents().stream()
                .map(component -> {
                    var response = PartialStructureComponentResponse.fromDomain(component);
                    response.add(linkTo(ComponentResources.class)
                            .slash(component.id())
                            .withSelfRel());
                    return response;
                })
                .toList();

        return ResponseEntity.ok().contentType(MediaTypes.HAL_JSON).body(responses);
    }

    @HasAccess(module = RBAC.Module.STRUCTURE_COMPONENT, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> getComponentById(@PathVariable(Constants.ID) String id) throws RmesException {
        String component = structureComponentService.getComponent(id);
        return ResponseEntity.status(HttpStatus.SC_OK).body(component);
    }

    @HasAccess(module = RBAC.Module.STRUCTURE_COMPONENT, privilege = RBAC.Privilege.PUBLISH)
    @PutMapping(value = "/{id}/validate", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> publishComponentById(@PathVariable(Constants.ID) String id) throws RmesException {
        String result = structureComponentService.publishComponent(id);
        return ResponseEntity.status(HttpStatus.SC_OK).body(result);
    }

    @HasAccess(module = RBAC.Module.STRUCTURE_COMPONENT, privilege = RBAC.Privilege.DELETE)
    @DeleteMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> deleteComponentById(@PathVariable(Constants.ID) String id) throws RmesException {
        structureComponentService.deleteComponent(id);
        return ResponseEntity.status(HttpStatus.SC_OK).build();
    }

    @HasAccess(module = RBAC.Module.STRUCTURE_COMPONENT, privilege = RBAC.Privilege.UPDATE)
    @PutMapping(value = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> updateComponentById(
            @PathVariable(Constants.ID) String id, @Valid @RequestBody ComponentRequest component)
            throws RmesException {
        return ResponseEntity.status(HttpStatus.SC_OK)
                .body(structureComponentService.updateComponent(id, component.toLegacyJson()));
    }

    @HasCreateAccess(module = RBAC.Module.STRUCTURE_COMPONENT, owners = "#component.contributor()")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> createComponent(@Valid @RequestBody ComponentRequest component) throws RmesException {
        String id = structureComponentService.createComponent(component.toLegacyJson());

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(id)
                .toUri();
        return ResponseEntity.created(location).body(id);
    }
}
