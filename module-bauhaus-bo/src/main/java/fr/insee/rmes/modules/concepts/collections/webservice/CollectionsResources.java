package fr.insee.rmes.modules.concepts.collections.webservice;

import static fr.insee.rmes.modules.commons.webservice.ValidationMessages.REQUIRED;
import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

import fr.insee.rmes.exceptions.ErrorCodes;
import fr.insee.rmes.modules.commons.configuration.ConditionalOnModule;
import fr.insee.rmes.modules.commons.webservice.ApiError;
import fr.insee.rmes.modules.concepts.collections.domain.exceptions.*;
import fr.insee.rmes.modules.concepts.collections.domain.model.CollectionExport;
import fr.insee.rmes.modules.concepts.collections.domain.model.CollectionExportType;
import fr.insee.rmes.modules.concepts.collections.domain.model.CollectionId;
import fr.insee.rmes.modules.concepts.collections.domain.port.clientside.CollectionsService;
import fr.insee.rmes.modules.concepts.concept.webservice.response.ConceptExportSizesResponse;
import fr.insee.rmes.modules.shared_kernel.domain.model.Language;
import fr.insee.rmes.modules.users.domain.model.RBAC;
import fr.insee.rmes.modules.users.webservice.HasAccess;
import fr.insee.rmes.modules.users.webservice.HasCreateAccess;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/concepts/collections")
@ConditionalOnModule("concepts")
public class CollectionsResources {
    private final CollectionsService service;

    public CollectionsResources(CollectionsService service) {
        this.service = service;
    }

    @GetMapping(produces = APPLICATION_JSON_VALUE)
    @HasAccess(module = RBAC.Module.CONCEPT_COLLECTION, privilege = RBAC.Privilege.READ)
    List<PartialCollectionResponse> getAll() {
        try {
            return this.service.getAllCollections().stream()
                    .map(PartialCollectionResponse::fromDomain)
                    .toList();
        } catch (CollectionsFetchException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), e);
        }
    }

    @GetMapping(value = "/dashboard", produces = APPLICATION_JSON_VALUE)
    @HasAccess(module = RBAC.Module.CONCEPT_COLLECTION, privilege = RBAC.Privilege.READ)
    List<CollectionDashboardItemResponse> getDashboard() {
        try {
            return this.service.getDashboard().stream()
                    .map(CollectionDashboardItemResponse::fromDomain)
                    .toList();
        } catch (CollectionsFetchException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), e);
        }
    }

    @GetMapping(value = "/toValidate", produces = APPLICATION_JSON_VALUE)
    @HasAccess(module = RBAC.Module.CONCEPT_COLLECTION, privilege = RBAC.Privilege.READ)
    List<CollectionToValidateResponse> getToValidate() {
        try {
            return this.service.getToValidate().stream()
                    .map(CollectionToValidateResponse::fromDomain)
                    .toList();
        } catch (CollectionsFetchException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), e);
        }
    }

    @GetMapping(value = "/{id}/members", produces = APPLICATION_JSON_VALUE)
    @HasAccess(module = RBAC.Module.CONCEPT_COLLECTION, privilege = RBAC.Privilege.READ)
    List<CollectionMemberResponse> getCollectionMembers(@PathVariable String id) {
        try {
            return this.service.getCollectionMembers(new CollectionId(id)).stream()
                    .map(CollectionMemberResponse::fromDomain)
                    .toList();
        } catch (InvalidCollectionIdException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        } catch (CollectionsFetchException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), e);
        }
    }

    @GetMapping("/{id}")
    @HasAccess(module = RBAC.Module.CONCEPT_COLLECTION, privilege = RBAC.Privilege.READ)
    CollectionResponse getById(@PathVariable String id) {
        try {
            return this.service
                    .getCollection(new CollectionId(id))
                    .map(CollectionResponse::fromDomain)
                    .orElseThrow(() ->
                            new ResponseStatusException(HttpStatus.NOT_FOUND, "Collection %s not found".formatted(id)));
        } catch (CollectionsFetchException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), e);
        } catch (InvalidCollectionIdException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
    }

    @ExceptionHandler(CollectionLabelAlreadyUsedException.class)
    ResponseEntity<ApiError> labelAlreadyUsed(CollectionLabelAlreadyUsedException e) {
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ApiError(e.getMessage(), ErrorCodes.CONCEPT_COLLECTION_EXISTING_PREF_LABEL_LG1));
    }

    @PostMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    @HasCreateAccess(module = RBAC.Module.CONCEPT_COLLECTION, owners = "{#collection.contributor()}")
    String create(@Valid @RequestBody CreateCollectionRequest collection, HttpServletResponse response) {
        try {
            var collectionId = this.service.createCollection(collection.toCreateCommand());

            URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                    .path("/{id}")
                    .buildAndExpand(collectionId.value())
                    .toUri();

            response.setStatus(HttpStatus.CREATED.value());
            response.setHeader(HttpHeaders.LOCATION, location.toString());

            return collectionId.value();
        } catch (InvalidCreateCollectionCommandException
                | InvalidCollectionIdException
                | MalformedLocalisedLabelException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        } catch (CollectionAlreadyExistsException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
        } catch (CollectionsSaveException | CollectionsFetchException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), e);
        }
    }

    @PutMapping("/{id}")
    @HasAccess(module = RBAC.Module.CONCEPT_COLLECTION, privilege = RBAC.Privilege.UPDATE)
    void update(@PathVariable String id, @Valid @RequestBody UpdateCollectionRequest collection) {
        try {

            if (!id.equalsIgnoreCase(collection.id())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The identifiers are not equal");
            }

            this.service.update(collection.toUpdateCommand());
        } catch (InvalidCreateCollectionCommandException | InvalidCollectionIdException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        } catch (CollectionsSaveException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), e);
        }
    }

    @GetMapping(value = "/export-sizes/{ids}", produces = APPLICATION_JSON_VALUE)
    @HasAccess(module = RBAC.Module.CONCEPT_COLLECTION, privilege = RBAC.Privilege.READ)
    ConceptExportSizesResponse estimateExportSizes(@PathVariable String ids) {
        try {
            List<CollectionId> collectionIds =
                    Arrays.stream(ids.split("_AND_")).map(CollectionId::new).toList();
            return ConceptExportSizesResponse.fromDomain(this.service.estimateExportSizes(collectionIds));
        } catch (InvalidCollectionIdException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        } catch (CollectionsFetchException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), e);
        }
    }

    @GetMapping(
            value = "/{id}/export/{type}",
            produces = {MediaType.APPLICATION_OCTET_STREAM_VALUE, "application/vnd.oasis.opendocument.text"})
    @HasAccess(module = RBAC.Module.CONCEPT_COLLECTION, privilege = RBAC.Privilege.READ)
    ResponseEntity<Resource> exportByType(
            @PathVariable String id,
            @PathVariable String type,
            @RequestParam("langue") Language langue,
            @RequestParam("withConcepts") boolean withConcepts) {
        try {
            CollectionExport export = this.service.exportCollectionByType(
                    new CollectionId(id), CollectionExportType.fromString(type), langue, withConcepts);
            return buildExportResponse(export);
        } catch (InvalidCollectionIdException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        } catch (CollectionsFetchException e) {
            return mapFetchException(e);
        }
    }

    @GetMapping(
            value = "/export-zip/{ids}/{type}",
            produces = {MediaType.APPLICATION_OCTET_STREAM_VALUE, "application/zip"})
    @HasAccess(module = RBAC.Module.CONCEPT_COLLECTION, privilege = RBAC.Privilege.READ)
    ResponseEntity<Resource> exportZip(
            @PathVariable String ids,
            @PathVariable String type,
            @RequestParam("langue") Language langue,
            @RequestParam("withConcepts") boolean withConcepts) {
        try {
            List<CollectionId> collectionIds =
                    Arrays.stream(ids.split("_AND_")).map(CollectionId::new).toList();
            CollectionExport export = this.service.exportCollectionsZip(
                    collectionIds, CollectionExportType.fromString(type), langue, withConcepts);
            return buildExportResponse(export);
        } catch (InvalidCollectionIdException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        } catch (CollectionsFetchException e) {
            return mapFetchException(e);
        }
    }

    private ResponseEntity<Resource> buildExportResponse(CollectionExport export) {
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + export.fileName() + "\"");
        headers.add("Access-Control-Expose-Headers", "Content-Disposition");
        return ResponseEntity.ok()
                .headers(headers)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(new ByteArrayResource(export.content()));
    }

    private ResponseEntity<Resource> mapFetchException(CollectionsFetchException e) {
        Throwable cause = e.getCause();
        if (cause instanceof CollectionNotFoundException) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, cause.getMessage(), e);
        }
        throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), e);
    }

    @GetMapping(
            value = "/{id}/export",
            produces = {MediaType.APPLICATION_OCTET_STREAM_VALUE, "application/vnd.oasis.opendocument.text"})
    @HasAccess(module = RBAC.Module.CONCEPT_COLLECTION, privilege = RBAC.Privilege.READ)
    ResponseEntity<Resource> export(@PathVariable String id) {
        try {
            return buildExportResponse(this.service.exportCollection(new CollectionId(id)));
        } catch (InvalidCollectionIdException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        } catch (CollectionsFetchException e) {
            return mapFetchException(e);
        }
    }

    @PutMapping(value = "/{id}/validate", consumes = APPLICATION_JSON_VALUE)
    @HasAccess(module = RBAC.Module.CONCEPT_COLLECTION, privilege = RBAC.Privilege.PUBLISH)
    ResponseEntity<Void> publish(
            @PathVariable String id, @Valid @RequestBody @NotEmpty(message = REQUIRED) List<String> collectionIds) {
        try {
            this.service.publishCollections(
                    collectionIds.stream().map(CollectionId::new).toList());
            return ResponseEntity.noContent().build();
        } catch (InvalidCollectionIdException | CollectionAlreadyPublishedException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        } catch (CollectionsFetchException e) {
            Throwable cause = e.getCause();
            if (cause instanceof CollectionNotFoundException) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, cause.getMessage(), e);
            }
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), e);
        } catch (CollectionsSaveException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, e.getMessage(), e);
        }
    }
}
