package fr.insee.rmes.modules.classifications.correspondences.webservice;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.Correspondence;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.CorrespondenceAssociation;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.CorrespondenceAssociationSummary;
import fr.insee.rmes.modules.classifications.correspondences.domain.model.PartialCorrespondence;
import fr.insee.rmes.modules.classifications.correspondences.domain.port.clientside.ClassificationCorrespondencesService;
import fr.insee.rmes.modules.commons.configuration.ConditionalOnModule;
import fr.insee.rmes.modules.users.domain.model.RBAC;
import fr.insee.rmes.modules.users.webservice.HasAccess;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/classifications")
@ConditionalOnModule("classifications")
public class ClassificationCorrespondencesResources {

    private final ClassificationCorrespondencesService correspondencesService;

    public ClassificationCorrespondencesResources(ClassificationCorrespondencesService correspondencesService) {
        this.correspondencesService = correspondencesService;
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/correspondences", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<PartialCorrespondence>> getCorrespondences() throws RmesException {
        return ResponseEntity.ok(correspondencesService.getCorrespondences());
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/correspondence/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Correspondence> getCorrespondence(@PathVariable(Constants.ID) String id)
            throws RmesException {
        return ResponseEntity.ok(correspondencesService.getCorrespondence(id));
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/correspondence/{id}/associations", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<CorrespondenceAssociationSummary>> getCorrespondenceAssociations(
            @PathVariable(Constants.ID) String id) throws RmesException {
        return ResponseEntity.ok(correspondencesService.getCorrespondenceAssociations(id));
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_CLASSIFICATION, privilege = RBAC.Privilege.READ)
    @GetMapping(
            value = "/correspondence/{correspondenceId}/association/{associationId}",
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CorrespondenceAssociation> getCorrespondenceAssociation(
            @PathVariable("correspondenceId") String correspondenceId,
            @PathVariable("associationId") String associationId)
            throws RmesException {
        return ResponseEntity.ok(correspondencesService.getCorrespondenceAssociation(correspondenceId, associationId));
    }
}
