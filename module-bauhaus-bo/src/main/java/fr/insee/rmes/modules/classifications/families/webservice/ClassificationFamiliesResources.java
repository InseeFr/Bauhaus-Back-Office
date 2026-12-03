package fr.insee.rmes.modules.classifications.families.webservice;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.families.domain.model.ClassificationFamily;
import fr.insee.rmes.modules.classifications.families.domain.model.ClassificationFamilyMember;
import fr.insee.rmes.modules.classifications.families.domain.port.clientside.ClassificationFamiliesService;
import fr.insee.rmes.modules.classifications.families.webservice.response.PartialClassificationFamilyResponse;
import fr.insee.rmes.modules.commons.configuration.ConditionalOnModule;
import fr.insee.rmes.modules.users.domain.model.RBAC;
import fr.insee.rmes.modules.users.webservice.HasAccess;
import java.util.List;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/classifications")
@ConditionalOnModule("classifications")
public class ClassificationFamiliesResources {

    private final ClassificationFamiliesService familiesService;

    public ClassificationFamiliesResources(ClassificationFamiliesService familiesService) {
        this.familiesService = familiesService;
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_FAMILY, privilege = RBAC.Privilege.READ)
    @GetMapping(
            value = "/families",
            produces = {MediaType.APPLICATION_JSON_VALUE, "application/hal+json"})
    public ResponseEntity<List<PartialClassificationFamilyResponse>> getFamilies() throws RmesException {
        List<PartialClassificationFamilyResponse> responses = familiesService.getFamilies().stream()
                .map(family -> {
                    var response = PartialClassificationFamilyResponse.fromDomain(family);
                    response.add(linkTo(ClassificationFamiliesResources.class)
                            .slash("family")
                            .slash(family.id())
                            .withSelfRel());
                    return response;
                })
                .toList();

        return ResponseEntity.ok().contentType(MediaTypes.HAL_JSON).body(responses);
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_FAMILY, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/family/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ClassificationFamily> getFamily(@PathVariable(Constants.ID) String id) throws RmesException {
        return ResponseEntity.ok(familiesService.getFamily(id));
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_FAMILY, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/family/{id}/members", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<ClassificationFamilyMember>> getFamilyMembers(@PathVariable(Constants.ID) String id)
            throws RmesException {
        return ResponseEntity.ok(familiesService.getFamilyMembers(id));
    }
}
