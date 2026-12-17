package fr.insee.rmes.modules.operations.series_groups.webservice;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.ErrorCodes;
import fr.insee.rmes.exceptions.RmesBadRequestException;
import fr.insee.rmes.exceptions.RmesNotFoundException;
import fr.insee.rmes.modules.commons.configuration.ConditionalOnModule;
import fr.insee.rmes.modules.operations.series_groups.domain.exceptions.SeriesGroupAlreadyExistsException;
import fr.insee.rmes.modules.operations.series_groups.domain.exceptions.SeriesGroupAlreadyPublishedException;
import fr.insee.rmes.modules.operations.series_groups.domain.exceptions.SeriesGroupNotFoundException;
import fr.insee.rmes.modules.operations.series_groups.domain.model.PartialSeriesGroup;
import fr.insee.rmes.modules.operations.series_groups.domain.port.clientside.SeriesGroupService;
import fr.insee.rmes.modules.users.domain.model.RBAC;
import fr.insee.rmes.modules.users.webservice.HasAccess;
import fr.insee.rmes.modules.users.webservice.HasCreateAccess;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/operations")
@ConditionalOnModule("operations")
public class SeriesGroupResources {

    private final SeriesGroupService seriesGroupService;

    public SeriesGroupResources(SeriesGroupService seriesGroupService) {
        this.seriesGroupService = seriesGroupService;
    }

    @GetMapping(value = "/series-groups", produces = MediaType.APPLICATION_JSON_VALUE)
    @HasAccess(module = RBAC.Module.OPERATION_SERIES_GROUP, privilege = RBAC.Privilege.READ)
    public List<PartialSeriesGroup> getSeriesGroups() throws RmesException {
        return seriesGroupService.getSeriesGroups();
    }

    @GetMapping(value = "/series-group/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @HasAccess(module = RBAC.Module.OPERATION_SERIES_GROUP, privilege = RBAC.Privilege.READ)
    public SeriesGroupResponse getSeriesGroup(@PathVariable(Constants.ID) String id) throws RmesException {
        try {
            return SeriesGroupResponse.fromDomain(seriesGroupService.getSeriesGroup(id));
        } catch (SeriesGroupNotFoundException e) {
            throw new RmesNotFoundException(e.getMessage());
        }
    }

    @PostMapping(value = "/series-group", consumes = MediaType.APPLICATION_JSON_VALUE)
    @HasCreateAccess(module = RBAC.Module.OPERATION_SERIES_GROUP, owners = "#body.contributor()")
    public ResponseEntity<String> createSeriesGroup(@Valid @RequestBody CreateSeriesGroupRequest body)
            throws RmesException {
        try {
            return ResponseEntity.ok(seriesGroupService.createSeriesGroup(body.toCreateCommand()));
        } catch (SeriesGroupAlreadyExistsException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        }
    }

    @PutMapping(value = "/series-group/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @HasAccess(module = RBAC.Module.OPERATION_SERIES_GROUP, privilege = RBAC.Privilege.UPDATE)
    public ResponseEntity<String> updateSeriesGroup(
            @PathVariable(Constants.ID) String id, @Valid @RequestBody SeriesGroupRequest body) throws RmesException {
        try {
            seriesGroupService.updateSeriesGroup(body.toUpdateCommand(id));
        } catch (SeriesGroupNotFoundException e) {
            throw new RmesNotFoundException(e.getMessage());
        }
        return ResponseEntity.ok(id);
    }

    @PutMapping("/series-group/{id}/validate")
    @HasAccess(module = RBAC.Module.OPERATION_SERIES_GROUP, privilege = RBAC.Privilege.PUBLISH)
    public ResponseEntity<String> validateSeriesGroup(@PathVariable(Constants.ID) String id) throws RmesException {
        try {
            seriesGroupService.validateSeriesGroup(id);
        } catch (SeriesGroupNotFoundException e) {
            throw new RmesNotFoundException(e.getMessage());
        } catch (SeriesGroupAlreadyPublishedException _) {
            throw new RmesBadRequestException(
                    ErrorCodes.ALREADY_PUBLISHED, "This series group is already published", "Series group: " + id);
        }
        return ResponseEntity.ok(id);
    }

    @GetMapping(value = "/series/{id}/series-groups", produces = MediaType.APPLICATION_JSON_VALUE)
    @HasAccess(module = RBAC.Module.OPERATION_SERIES, privilege = RBAC.Privilege.READ)
    public List<PartialSeriesGroup> getGroupsOfSeries(@PathVariable(Constants.ID) String id) throws RmesException {
        return seriesGroupService.getGroupsOfSeries(id);
    }

    @PutMapping(value = "/series/{id}/series-groups", consumes = MediaType.APPLICATION_JSON_VALUE)
    @HasAccess(module = RBAC.Module.OPERATION_SERIES, privilege = RBAC.Privilege.UPDATE)
    public ResponseEntity<String> setGroupsOfSeries(
            @PathVariable(Constants.ID) String id, @Valid @RequestBody List<@NotBlank String> groupIds)
            throws RmesException {
        seriesGroupService.setGroupsOfSeries(id, groupIds);
        return ResponseEntity.ok(id);
    }
}
