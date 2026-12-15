package fr.insee.rmes.modules.ddi.physical_instances.webservice;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;

import fr.insee.rmes.Constants;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausUriBuilder;
import fr.insee.rmes.modules.commons.security.PublicEndpoint;
import fr.insee.rmes.modules.commons.webservice.ApiError;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.InvalidDdi4JsonException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi3Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnitResponse;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.MutualizedCodeListCodes;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialCodesList;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialPhysicalInstance;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDI3toDDI4ConverterService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDI4toDDI3ConverterService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIItemConvertService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.Ddi4SchemaService;
import fr.insee.rmes.modules.ddi.physical_instances.webservice.response.CodeListSummaryResponse;
import fr.insee.rmes.modules.ddi.physical_instances.webservice.response.OperationStudyUnitResponse;
import fr.insee.rmes.modules.ddi.physical_instances.webservice.response.PartialPhysicalInstanceResponse;
import fr.insee.rmes.modules.ddi.physical_instances.webservice.response.PhysicalInstanceParentsResponse;
import fr.insee.rmes.modules.ddi.physical_instances.webservice.response.PhysicalInstanceSearchResponse;
import fr.insee.rmes.modules.ddi.physical_instances.webservice.response.ValidationResponse;
import fr.insee.rmes.modules.users.domain.exceptions.MissingUserInformationException;
import fr.insee.rmes.modules.users.domain.model.RBAC;
import fr.insee.rmes.modules.users.domain.model.User;
import fr.insee.rmes.modules.users.domain.port.clientside.UserService;
import fr.insee.rmes.modules.users.webservice.HasAccess;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping(
        value = "/ddi",
        produces = {"application/hal+json", MediaType.APPLICATION_JSON_VALUE})
public class DdiResources {

    static final String DDI4_INVALID = "DDI4_INVALID";

    /** Paramètre de filtre du endpoint {@code /operation/{id}/fichiers} (#1176). */
    static final String DATE_MISE_A_JOUR = "dateMiseAJour";

    private final DDIService ddiService;
    private final DDI4toDDI3ConverterService ddi4toDdi3ConverterService;
    private final DDI3toDDI4ConverterService ddi3toDdi4ConverterService;
    private final DDIItemConvertService ddiItemConvertService;
    private final UserService userService;
    private final BauhausUriBuilder bauhausUriBuilder;
    private final Ddi4SchemaService ddi4SchemaService;

    public DdiResources(
            DDIService ddiService,
            DDI4toDDI3ConverterService ddi4toDdi3ConverterService,
            DDI3toDDI4ConverterService ddi3toDdi4ConverterService,
            DDIItemConvertService ddiItemConvertService,
            UserService userService,
            BauhausUriBuilder bauhausUriBuilder,
            Ddi4SchemaService ddi4SchemaService) {
        this.ddiService = ddiService;
        this.ddi4toDdi3ConverterService = ddi4toDdi3ConverterService;
        this.ddi3toDdi4ConverterService = ddi3toDdi4ConverterService;
        this.ddiItemConvertService = ddiItemConvertService;
        this.userService = userService;
        this.bauhausUriBuilder = bauhausUriBuilder;
        this.ddi4SchemaService = ddi4SchemaService;
    }

    @GetMapping("/physical-instance")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.READ)
    public ResponseEntity<List<PartialPhysicalInstanceResponse>> getPhysicalInstances(
            @AuthenticationPrincipal Object principal) {
        List<PartialPhysicalInstance> instances = resolvePhysicalInstances(principal);

        List<PartialPhysicalInstanceResponse> responses = instances.stream()
                .map(instance -> {
                    var response = PartialPhysicalInstanceResponse.fromDomain(instance);
                    response.add(linkTo(DdiResources.class)
                            .slash("physical-instance")
                            .slash(instance.agency())
                            .slash(instance.id())
                            .withSelfRel());
                    return response;
                })
                .toList();

        return ResponseEntity.ok()
                .contentType(org.springframework.hateoas.MediaTypes.HAL_JSON)
                .body(responses);
    }

    /**
     * Fichiers de données d'une opération, pour sa fiche dans le module opérations : les
     * PhysicalInstances de toutes les StudyUnits qui la reflètent, qu'elles la désignent par son IRI
     * de publication ou de gestion.
     */
    @GetMapping("/operation/{id}/physical-instances")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.READ)
    public ResponseEntity<List<PartialPhysicalInstanceResponse>> getOperationPhysicalInstances(
            @PathVariable(Constants.ID) String id) {
        return ResponseEntity.ok(ddiService.getPhysicalInstancesByOperation(id).stream()
                .map(PartialPhysicalInstanceResponse::fromDomain)
                .toList());
    }

    /**
     * Études d'une opération, chacune avec le groupe (miroir de la série) qui la classe : c'est là
     * que la fiche de l'opération range un nouveau fichier de données.
     */
    @GetMapping("/operation/{id}/study-units")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.READ)
    public ResponseEntity<List<OperationStudyUnitResponse>> getOperationStudyUnits(
            @PathVariable(Constants.ID) String id) {
        return ResponseEntity.ok(ddiService.getStudyUnitsByOperation(id).stream()
                .map(OperationStudyUnitResponse::fromDomain)
                .toList());
    }

    @GetMapping("/physical-instance/search")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.READ)
    public ResponseEntity<List<PhysicalInstanceSearchResponse>> searchPhysicalInstances(
            @RequestHeader(value = HttpHeaders.CACHE_CONTROL, required = false) String cacheControl,
            @AuthenticationPrincipal Object principal) {
        if (requestsCacheBypass(cacheControl)) {
            ddiService.evictPhysicalInstanceSearchRowsCache();
        }
        List<PhysicalInstanceSearchResponse> responses = resolveByReadStampStrategy(
                        principal,
                        ddiService::searchPhysicalInstancesFilteredByStamp,
                        ddiService::searchPhysicalInstances)
                .stream()
                .map(PhysicalInstanceSearchResponse::fromDomain)
                .toList();

        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(responses);
    }

    @GetMapping("/mutualized-codes-list")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.READ)
    public ResponseEntity<List<CodeListSummaryResponse>> getMutualizedCodesLists(
            @RequestHeader(value = HttpHeaders.CACHE_CONTROL, required = false) String cacheControl) {
        if (requestsCacheBypass(cacheControl)) {
            ddiService.evictMutualizedCodesListsCache();
        }
        List<PartialCodesList> codesLists = ddiService.getMutualizedCodesLists();

        List<CodeListSummaryResponse> responses = codesLists.stream()
                .map(codesList -> new CodeListSummaryResponse(
                        codesList.agency(),
                        codesList.id(),
                        codesList.label(),
                        codesList.name(),
                        codesList.versionDate()))
                .toList();

        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(responses);
    }

    /**
     * Vide toutes les régions de cache Colectica, pour prendre en compte des modifications faites hors
     * de Bauhaus sans attendre l'expiration. Réservé aux administrateurs.
     */
    @DeleteMapping("/cache")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.ADMINISTRATION)
    public ResponseEntity<Void> evictCaches() {
        ddiService.evictAllCaches();
        return ResponseEntity.noContent().build();
    }

    /**
     * Le client peut forcer un rafraîchissement en envoyant l'en-tête HTTP standard
     * {@code Cache-Control: no-cache} (ou {@code no-store}) sur le GET : la région concernée est
     * alors vidée avant que la réponse ne soit recalculée depuis Colectica.
     */
    private static boolean requestsCacheBypass(String cacheControl) {
        if (cacheControl == null) {
            return false;
        }
        String normalized = cacheControl.toLowerCase();
        return (normalized.contains("no-cache") || normalized.contains("no-store"));
    }

    @GetMapping("/mutualized-codes-list/{agencyId}/{id}")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.READ)
    public ResponseEntity<Ddi4Response> getMutualizedCodesList(
            @PathVariable String agencyId, @PathVariable(Constants.ID) String id) {
        Ddi4Response response = ddiService.getMutualizedCodesList(agencyId, id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(response);
    }

    /**
     * Vue allégée d'une liste de codes mutualisée (valeur + libellé par code), pour l'affichage en
     * lecture seule : ~15 fois plus légère que le DDI4 complet de {@code /mutualized-codes-list/{agencyId}/{id}}.
     * 404 pour une liste non mutualisée, qui garde l'endpoint complet.
     */
    @GetMapping("/mutualized-codes-list/{agencyId}/{id}/codes")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.READ)
    public ResponseEntity<MutualizedCodeListCodes> getMutualizedCodeListCodes(
            @PathVariable String agencyId, @PathVariable(Constants.ID) String id) {
        MutualizedCodeListCodes codes = ddiService.getMutualizedCodeListCodes(agencyId, id);
        return codes == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(codes);
    }

    private List<PartialPhysicalInstance> resolvePhysicalInstances(Object principal) {
        return resolveByReadStampStrategy(
                principal, ddiService::getPhysicalInstancesFilteredByStamp, ddiService::getPhysicalInstances);
    }

    /**
     * Applique la stratégie READ de DDI_PHYSICALINSTANCE : ALL renvoie la liste
     * complète, STAMP la liste filtrée par les stamps de l'utilisateur courant,
     * NONE une liste vide. La stratégie est celle de {@code computeStrategy}, comme pour
     * {@code @HasAccess} : un agent de source INSEE lit tout. Faute d'utilisateur résolu, la liste est vide.
     */
    private <T> List<T> resolveByReadStampStrategy(
            Object principal, Function<Set<String>, List<T>> filteredByStamp, Supplier<List<T>> unfiltered) {
        try {
            User user = userService.findUser(principal).orElse(User.EMPTY_USER);
            RBAC.Strategy strategy =
                    userService.computeStrategy(user, RBAC.Module.DDI_PHYSICALINSTANCE, RBAC.Privilege.READ);
            return switch (strategy) {
                case ALL -> unfiltered.get();
                case STAMP -> filteredByStamp.apply(user.getStamps());
                case NONE -> List.of();
            };
        } catch (MissingUserInformationException _) {
            return List.of();
        }
    }

    @PostMapping("/physical-instance")
    @PreAuthorize(
            "@propertiesAccessPrivilegesChecker.hasAccess('DDI_PHYSICALINSTANCE', 'CREATE', #request.groupAgency + '|' + #request.groupId, authentication.principal)")
    public ResponseEntity<Ddi4Response> createPhysicalInstance(
            @Valid @RequestBody PhysicalInstanceCreationRequest request) {
        Ddi4Response response = ddiService.createPhysicalInstance(request.toDomain());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(response);
    }

    @GetMapping("/physical-instance/{agencyId}/{id}")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.READ)
    public ResponseEntity<Ddi4Response> getDdi4PhysicalInstance(
            @PathVariable String agencyId, @PathVariable(Constants.ID) String id) {
        Ddi4Response response = ddiService.getDdi4PhysicalInstance(agencyId, id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(response);
    }

    @GetMapping("/physical-instance/{agencyId}/{id}/parents")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.READ)
    public ResponseEntity<PhysicalInstanceParentsResponse> getPhysicalInstanceParents(
            @PathVariable String agencyId, @PathVariable(Constants.ID) String id) {
        PhysicalInstanceParentsResponse response =
                PhysicalInstanceParentsResponse.fromDomain(ddiService.getPhysicalInstanceParents(agencyId, id));
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(response);
    }

    @GetMapping("/physical-instance/{agencyId}/{id}/codeslists")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.READ)
    public ResponseEntity<List<CodeListSummaryResponse>> getPhysicalInstanceCodesLists(
            @PathVariable String agencyId, @PathVariable(Constants.ID) String id) {
        List<CodeListSummaryResponse> codeLists = ddiService.getPhysicalInstanceCodeLists(agencyId, id).stream()
                .map(CodeListSummaryResponse::fromDdi4CodeList)
                .toList();
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(codeLists);
    }

    @PatchMapping("/physical-instance/{agencyId}/{id}")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.UPDATE)
    public ResponseEntity<Ddi4Response> updatePhysicalInstance(
            @PathVariable String agencyId,
            @PathVariable String id,
            @Valid @RequestBody PhysicalInstanceUpdateRequest request) {
        Ddi4Response updatedInstance = ddiService.updatePhysicalInstance(agencyId, id, request.toDomain());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(updatedInstance);
    }

    @PostMapping("/physical-instance/{agencyId}/{id}/duplicate")
    @PreAuthorize(
            "@propertiesAccessPrivilegesChecker.hasAccess('DDI_PHYSICALINSTANCE', 'CREATE', #request.groupAgency + '|' + #request.groupId, authentication.principal)")
    public ResponseEntity<Ddi4Response> duplicatePhysicalInstance(
            @PathVariable String agencyId,
            @PathVariable String id,
            @Valid @RequestBody PhysicalInstanceDuplicationRequest request) {
        Ddi4Response copy = ddiService.duplicatePhysicalInstance(agencyId, id, request.toDomain());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(copy);
    }

    /**
     * Nouvelle PhysicalInstance dans l'Étude de la source, réutilisant une partie de ses variables
     * sans les copier (#1674).
     */
    @PostMapping("/physical-instance/{agencyId}/{id}/reuse-variables")
    @PreAuthorize(
            "@propertiesAccessPrivilegesChecker.hasAccess('DDI_PHYSICALINSTANCE', 'CREATE', #request.groupAgency + '|' + #request.groupId, authentication.principal)")
    public ResponseEntity<Ddi4Response> reuseVariables(
            @PathVariable String agencyId,
            @PathVariable String id,
            @Valid @RequestBody PhysicalInstanceReuseVariablesRequest request) {
        Ddi4Response created = ddiService.reuseVariables(agencyId, id, request.toDomain());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(created);
    }

    /**
     * Nouvelle période (#1672) : une PhysicalInstance dans une autre Étude du groupe de la source, qui
     * copie les variables choisies (avec {@code BasedOn}) ou réutilise celles déjà dérivées d'elles.
     */
    @PostMapping("/physical-instance/{agencyId}/{id}/rollover")
    @PreAuthorize(
            "@propertiesAccessPrivilegesChecker.hasAccess('DDI_PHYSICALINSTANCE', 'CREATE', #request.groupAgency + '|' + #request.groupId, authentication.principal)")
    public ResponseEntity<Ddi4Response> rollover(
            @PathVariable String agencyId,
            @PathVariable String id,
            @Valid @RequestBody PhysicalInstanceRolloverRequest request) {
        Ddi4Response created = ddiService.rollover(agencyId, id, request.toDomain());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(created);
    }

    @PutMapping("/physical-instance/{agencyId}/{id}")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.UPDATE)
    public ResponseEntity<Void> replacePhysicalInstance(
            @PathVariable String agencyId,
            @PathVariable String id,
            @Valid @ContainsPhysicalInstance @RequestBody Ddi4Response ddi4Response) {
        // 204 : relire une grosse PI coûte des dizaines de secondes, le front la recharge par le GET.
        ddiService.updateFullPhysicalInstance(agencyId, id, ddi4Response);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/convert/ddi4-to-ddi3")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.READ)
    public ResponseEntity<String> convertDdi4ToDdi3(@RequestBody Ddi4Response ddi4) {
        String ddi3Xml = ddi4toDdi3ConverterService.convertDdi4ToDdi3Xml(ddi4);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML).body(ddi3Xml);
    }

    @PostMapping("/convert/ddi3-to-ddi4")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.READ)
    public ResponseEntity<Ddi4Response> convertDdi3ToDdi4(@RequestBody Ddi3Response ddi3) {
        String schemaUrl = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/ddi/schema")
                .toUriString();
        Ddi4Response ddi4 = ddi3toDdi4ConverterService.convertDdi3ToDdi4(ddi3, schemaUrl);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(ddi4);
    }

    @GetMapping("/schema")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.READ)
    public ResponseEntity<String> getDdiSchema() {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(ddi4SchemaService.schemaDocument());
    }

    @GetMapping(value = "/public/item/{agency}/{id}/{version}", produces = MediaType.APPLICATION_XML_VALUE)
    @PublicEndpoint
    public ResponseEntity<String> getItemXmlByVersion(
            @PathVariable String agency, @PathVariable String id, @PathVariable String version) {
        String xml = DdiResponses.found(ddiService.getItemXml(agency, id, version));
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML).body(xml);
    }

    @GetMapping(value = "/public/item/{agency}/{id}/{version}", produces = MediaType.APPLICATION_JSON_VALUE)
    @PublicEndpoint
    public ResponseEntity<String> getItemJsonByVersion(
            @PathVariable String agency, @PathVariable String id, @PathVariable String version) {
        String xml = DdiResponses.found(ddiService.getItemXml(agency, id, version));
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(ddiItemConvertService.convert(xml).toString());
    }

    @GetMapping(value = "/public/item/{agency}/{id}", produces = MediaType.APPLICATION_XML_VALUE)
    @PublicEndpoint
    public ResponseEntity<String> getItemXml(@PathVariable String agency, @PathVariable String id) {
        String xml = DdiResponses.found(ddiService.getItemXml(agency, id));
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML).body(xml);
    }

    @GetMapping(value = "/public/item/{agency}/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @PublicEndpoint
    public ResponseEntity<String> getItemJson(@PathVariable String agency, @PathVariable String id) {
        String xml = DdiResponses.found(ddiService.getItemXml(agency, id));
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .body(ddiItemConvertService.convert(xml).toString());
    }

    /**
     * Endpoint #485 : {@code GET /ddi/codelist/{agency}/{id}[/{version}]} renvoie une CodeList et ses
     * Categories référencées, en DDI 3.3 XML (multi-fragments {@code <FragmentInstance>}) ou DDI 4 JSON
     * selon la négociation de contenu. Le préfixe {@code /ddi} est requis par la redirection Gravitee,
     * qui ne route vers Bauhaus que les chemins commençant par {@code /ddi/}.
     */
    @GetMapping(value = "/public/codelist/{agency}/{id}/{version}", produces = MediaType.APPLICATION_XML_VALUE)
    @PublicEndpoint
    public ResponseEntity<String> getCodeListXmlByVersion(
            @PathVariable String agency, @PathVariable String id, @PathVariable String version) {
        return DdiResponses.xml(ddiService.getCodeListXml(agency, id, version));
    }

    @GetMapping(value = "/public/codelist/{agency}/{id}/{version}", produces = MediaType.APPLICATION_JSON_VALUE)
    @PublicEndpoint
    public ResponseEntity<Ddi4Response> getCodeListJsonByVersion(
            @PathVariable String agency, @PathVariable String id, @PathVariable String version) {
        return DdiResponses.json(ddiService.getCodeList(agency, id, version));
    }

    @GetMapping(value = "/public/codelist/{agency}/{id}", produces = MediaType.APPLICATION_XML_VALUE)
    @PublicEndpoint
    public ResponseEntity<String> getCodeListXml(@PathVariable String agency, @PathVariable String id) {
        return DdiResponses.xml(ddiService.getCodeListXml(agency, id, null));
    }

    @GetMapping(value = "/public/codelist/{agency}/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @PublicEndpoint
    public ResponseEntity<Ddi4Response> getCodeListJson(@PathVariable String agency, @PathVariable String id) {
        return DdiResponses.json(ddiService.getCodeList(agency, id, null));
    }

    /**
     * Endpoint #496 : {@code GET /ddi/operation/{id}/fichiers} renvoie le StudyUnit d'une opération
     * en DDI 3.3 XML ou DDI 4 JSON selon la négociation de contenu (en-tête {@code Accept}), de manière
     * cohérente avec les autres services DDI ({@code /ddi/item}, {@code /ddi/codelist}).
     * <p>
     * Depuis #1145 la sortie ne se limite plus au StudyUnit : les PhysicalInstances qu'il référence
     * sont déréférencées et l'accompagnent — fragments d'une même {@code <FragmentInstance>} côté
     * XML, items de l'enveloppe {@code topLevelReferences}/{@code items} côté JSON.
     * <p>
     * #1176 : {@code dateMiseAJour} ({@code AAAA-MM-JJ}, à 0:00:00 heure de Paris) ne garde que les
     * PhysicalInstances modifiées à cette date ou après ; la StudyUnit sort toujours. Une date mal
     * formée répond 400.
     */
    @GetMapping(value = "/public/operation/{id}/fichiers", produces = MediaType.APPLICATION_JSON_VALUE)
    @PublicEndpoint
    public ResponseEntity<Ddi4StudyUnitResponse> getOperationStudyUnitJson(
            @PathVariable(Constants.ID) String id,
            @RequestParam(name = DATE_MISE_A_JOUR, required = false) @DateTimeFormat(iso = ISO.DATE) @Nullable
                    LocalDate dateMiseAJour) {
        String operationIri = bauhausUriBuilder.getCompleteUriPublication("operation", id);

        return DdiResponses.json(ddiService
                .getStudyUnitByOperationIri(operationIri, dateMiseAJour)
                .orElse(null));
    }

    @GetMapping(value = "/public/operation/{id}/fichiers", produces = MediaType.APPLICATION_XML_VALUE)
    @PublicEndpoint
    public ResponseEntity<String> getOperationStudyUnitXml(
            @PathVariable(Constants.ID) String id,
            @RequestParam(name = DATE_MISE_A_JOUR, required = false) @DateTimeFormat(iso = ISO.DATE) @Nullable
                    LocalDate dateMiseAJour) {
        String operationIri = bauhausUriBuilder.getCompleteUriPublication("operation", id);
        return DdiResponses.xml(ddiService
                .getStudyUnitXmlByOperationIri(operationIri, dateMiseAJour)
                .orElse(null));
    }

    @PostMapping("/validate")
    @HasAccess(module = RBAC.Module.DDI_PHYSICALINSTANCE, privilege = RBAC.Privilege.PUBLISH)
    public ResponseEntity<Object> validateDdi4(@RequestBody String jsonData) {
        try {
            // Le DDI 4 circule déjà sous l'enveloppe du schéma ({topLevelReferences, items}) :
            // rien à traduire ici. Le schéma est compilé une fois pour toutes par le validateur.
            List<String> errors = ddi4SchemaService.validate(jsonData);

            if (errors.isEmpty()) {
                return ResponseEntity.ok()
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(ValidationResponse.success());
            } else {
                return invalidDdi4(errors);
            }
        } catch (InvalidDdi4JsonException e) {
            // Seul un document mal formé vaut un 400 : une panne de chargement du schéma doit
            // remonter en 500 plutôt que de se déguiser en erreur de saisie.
            return invalidDdi4(List.of("Invalid JSON: " + e.getMessage()));
        }
    }

    /**
     * Document hors schéma : 400 {@link ApiError}, une erreur par écart. Les écarts portent leur
     * propre chemin JSON dans leur texte : ils sont rattachés au corps entier.
     */
    private static ResponseEntity<Object> invalidDdi4(List<String> violations) {
        List<ApiError.FieldError> errors =
                violations.stream().map(ApiError.FieldError::onWholeBody).toList();
        return ResponseEntity.badRequest()
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiError.invalid(DDI4_INVALID, errors));
    }
}
