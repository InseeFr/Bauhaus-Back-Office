package fr.insee.rmes.modules.classifications.series.webservice;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.series.domain.model.ClassificationSeries;
import fr.insee.rmes.modules.classifications.series.domain.model.ClassificationSeriesMember;
import fr.insee.rmes.modules.classifications.series.domain.port.clientside.ClassificationSeriesService;
import fr.insee.rmes.modules.classifications.series.webservice.response.PartialClassificationSeriesResponse;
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
public class ClassificationSeriesResources {

    private final ClassificationSeriesService seriesService;

    public ClassificationSeriesResources(ClassificationSeriesService seriesService) {
        this.seriesService = seriesService;
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_SERIES, privilege = RBAC.Privilege.READ)
    @GetMapping(
            value = "/series",
            produces = {MediaType.APPLICATION_JSON_VALUE, "application/hal+json"})
    public ResponseEntity<List<PartialClassificationSeriesResponse>> getSeries() throws RmesException {
        List<PartialClassificationSeriesResponse> responses = seriesService.getSeries().stream()
                .map(series -> {
                    var response = PartialClassificationSeriesResponse.fromDomain(series);
                    response.add(linkTo(ClassificationSeriesResources.class)
                            .slash("series")
                            .slash(series.id())
                            .withSelfRel());
                    return response;
                })
                .toList();

        return ResponseEntity.ok().contentType(MediaTypes.HAL_JSON).body(responses);
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_SERIES, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/series/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ClassificationSeries> getOneSeries(@PathVariable(Constants.ID) String id)
            throws RmesException {
        return ResponseEntity.ok(seriesService.getOneSeries(id));
    }

    @HasAccess(module = RBAC.Module.CLASSIFICATION_SERIES, privilege = RBAC.Privilege.READ)
    @GetMapping(value = "/series/{id}/members", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<ClassificationSeriesMember>> getSeriesMembers(@PathVariable(Constants.ID) String id)
            throws RmesException {
        return ResponseEntity.ok(seriesService.getSeriesMembers(id));
    }
}
