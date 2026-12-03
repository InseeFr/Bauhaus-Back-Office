package fr.insee.rmes.modules.classifications.nomenclatures.webservice;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.ErrorCodes;
import fr.insee.rmes.exceptions.RmesBadRequestException;
import fr.insee.rmes.exceptions.RmesNotFoundException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.exceptions.ClassificationAlreadyPublishedException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.exceptions.ClassificationNotFoundException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationDetail;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItemDetail;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItemNotes;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationLevel;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationLevelMember;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.Narrower;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassificationItem;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassificationLevel;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationItemsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationLevelsService;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.clientside.ClassificationsService;
import fr.insee.rmes.modules.classifications.nomenclatures.webservice.response.PartialClassificationResponse;
import fr.insee.rmes.modules.commons.configuration.ConditionalOnModule;
import fr.insee.rmes.modules.commons.configuration.swagger.model.Id;
import fr.insee.rmes.modules.users.domain.model.RBAC;
import fr.insee.rmes.modules.users.webservice.HasAccess;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/classifications")
@ConditionalOnModule("classifications")
public class ClassificationsResources {

    private final ClassificationsService classificationsService;

    private final ClassificationLevelsService classificationLevelsService;

    private final ClassificationItemsService classificationItemsService;

    public ClassificationsResources(
            ClassificationsService classificationsService,
            ClassificationLevelsService classificationLevelsService,
            ClassificationItemsService classificationItemsService) {
        this.classificationsService = classificationsService;
        this.classificationLevelsService = classificationLevelsService;
        this.classificationItemsService = classificationItemsService;
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.READ)
    @GetMapping(
            value = "",
            produces = {MediaType.APPLICATION_JSON_VALUE, "application/hal+json"})
    public ResponseEntity<List<PartialClassificationResponse>> getClassifications() throws RmesException {
        List<PartialClassificationResponse> responses = classificationsService.getClassifications().stream()
                .map(classification -> {
                    var response = PartialClassificationResponse.fromDomain(classification);
                    response.add(linkTo(ClassificationsResources.class)
                            .slash("classification")
                            .slash(classification.id())
                            .withSelfRel());
                    return response;
                })
                .toList();

        return ResponseEntity.ok().contentType(MediaTypes.HAL_JSON).body(responses);
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/classification/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ClassificationDetail> getClassification(@PathVariable(Constants.ID) String id)
            throws RmesException {
        return ResponseEntity.ok(classificationsService.getClassification(id));
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.UPDATE)
    @PutMapping(value = "/classification/{id}")
    public ResponseEntity<Id> updateClassification(
            @PathVariable(Constants.ID) Id id, @Valid @RequestBody ClassificationRequest classification)
            throws RmesException {
        classificationsService.updateClassification(classification.toDomain(id.identifier()));
        return ResponseEntity.ok(id);
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.PUBLISH)
    @PutMapping(value = "/classification/{id}/validate")
    public ResponseEntity<Id> publishClassification(@PathVariable(Constants.ID) Id id) throws RmesException {
        try {
            classificationsService.publishClassification(id.identifier());
        } catch (ClassificationNotFoundException e) {
            throw new RmesNotFoundException(ErrorCodes.CLASSIFICATION_UNKNOWN_ID, "Classification not found", e.id());
        } catch (ClassificationAlreadyPublishedException e) {
            throw new RmesBadRequestException(
                    ErrorCodes.ALREADY_PUBLISHED,
                    "This classification is already published",
                    "Classification: " + e.id());
        }
        return ResponseEntity.ok(id);
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/classification/{id}/items", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<PartialClassificationItem>> getClassificationItems(@PathVariable(Constants.ID) String id)
            throws RmesException {
        return ResponseEntity.ok(classificationItemsService.getItems(id));
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/classification/{id}/levels", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<PartialClassificationLevel>> getClassificationLevels(
            @PathVariable(Constants.ID) String id) throws RmesException {
        return ResponseEntity.ok(classificationLevelsService.getLevels(id));
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/classification/{id}/level/{levelId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ClassificationLevel> getClassificationLevel(
            @PathVariable(Constants.ID) String id, @PathVariable("levelId") String levelId) throws RmesException {
        return ResponseEntity.ok(classificationLevelsService.getLevel(id, levelId));
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.READ)
    @GetMapping(
            value = "/classification/{classificationId}/level/{levelId}/members",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<ClassificationLevelMember>> getClassificationLevelMembers(
            @PathVariable("classificationId") String classificationId, @PathVariable("levelId") String levelId)
            throws RmesException {
        return ResponseEntity.ok(classificationLevelsService.getLevelMembers(classificationId, levelId));
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/classification/{classificationId}/item/{itemId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ClassificationItemDetail> getClassificationItem(
            @PathVariable("classificationId") String classificationId, @PathVariable("itemId") String itemId)
            throws RmesException {
        return ResponseEntity.ok(classificationItemsService.getItem(classificationId, itemId));
    }

    // Un poste hérite des contributeurs de sa nomenclature : l'identifiant contrôlé par @HasAccess
    // (`id`) est donc celui de la nomenclature.
    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.UPDATE)
    @PutMapping(value = "/classification/{id}/item/{itemId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> updateClassificationItem(
            @PathVariable(Constants.ID) String id,
            @PathVariable("itemId") String itemId,
            @Valid @RequestBody ClassificationItemRequest item)
            throws RmesException {
        classificationItemsService.updateItem(id, item.toDomain(itemId));
        return ResponseEntity.ok(itemId);
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.READ)
    @GetMapping(
            value = "/classification/{classificationId}/item/{itemId}/notes/{conceptVersion}",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ClassificationItemNotes> getClassificationItemNotes(
            @PathVariable("classificationId") String classificationId,
            @PathVariable("itemId") String itemId,
            @PathVariable("conceptVersion") int conceptVersion)
            throws RmesException {
        return ResponseEntity.ok(classificationItemsService.getItemNotes(classificationId, itemId, conceptVersion));
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.READ)
    @GetMapping(
            value = "/classification/{classificationId}/item/{itemId}/narrowers",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<Narrower>> getClassificationItemNarrowers(
            @PathVariable("classificationId") String classificationId, @PathVariable("itemId") String itemId)
            throws RmesException {
        return ResponseEntity.ok(classificationItemsService.getItemNarrowers(classificationId, itemId));
    }
}
