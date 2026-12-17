package fr.insee.rmes.modules.ddi.physical_instances.init;

import static fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.AbstractColecticaItemRepository.generateDeterministicUuid;

import fr.insee.ddi.lifecycle33.instance.FragmentDocument;
import fr.insee.ddi.lifecycle33.logicalproduct.CodeListGroupType;
import fr.insee.ddi.lifecycle33.logicalproduct.VariableGroupType;
import fr.insee.ddi.lifecycle33.logicalproduct.VariableSchemeType;
import fr.insee.ddi.lifecycle33.reusable.ContentType;
import fr.insee.ddi.lifecycle33.reusable.LabelType;
import fr.insee.ddi.lifecycle33.reusable.ReferenceType;
import fr.insee.ddi.lifecycle33.reusable.TypeOfObjectType;
import fr.insee.rmes.colectica.client.ColecticaClient;
import fr.insee.rmes.colectica.client.dto.ColecticaCreateItemRequest;
import fr.insee.rmes.colectica.client.dto.ColecticaItemResponse;
import fr.insee.rmes.colectica.client.dto.ColecticaResponse;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.freemarker.FreeMarkerUtils;
import fr.insee.rmes.graphdb.SparqlLiterals;
import fr.insee.rmes.json.JSONUtils;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Citation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Code;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CodeRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CogsDate;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CreatePhysicalInstanceRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi3Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Category;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CategoryScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CodeList;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CodeListScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4DataRelationship;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Group;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4LogicalProduct;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4ManagedMissingValuesRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4ManagedRepresentationScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4PhysicalInstance;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Variable;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4VariableScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangStrings;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LogicalRecord;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceIds;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.ValueType;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.VariableRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.VariablesInRecord;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDIService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.GroupService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.StudyUnitService;
import fr.insee.rmes.modules.ddi.physical_instances.domain.services.DDI4toDDI3ConverterService;
import fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.ColecticaConfiguration;
import fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.ColecticaItemTypes;
import fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.ColecticaItems;
import fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.MutualizedCodesProperties;
import fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.RepositoryPublicationReader;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;
import org.json.JSONArray;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

/**
 * Configuration activated when {@code fr.insee.rmes.bauhaus.colectica.init=true}.
 * <p>
 * At application startup, this bean:
 * <ol>
 *   <li>Queries GraphDB via SPARQL to fetch series and their operations</li>
 *   <li>Deprecates ONLY the groups and study units this init manipulates (those derived from the
 *       series/operations read above, all variants included), leaving every other Colectica item untouched</li>
 *   <li>Creates StudyUnits FIRST (so they exist with full content)</li>
 *   <li>For each Group variant, creates (initially empty) CodeListScheme, CategoryScheme and
 *       ManagedRepresentationScheme and the LogicalProduct that files them, then the Group itself —
 *       with StudyUnitReferences (pointing to existing StudyUnits) and a LogicalProductReference,
 *       so each Group exposes the Group → LogicalProduct → schemes chain</li>
 * </ol>
 * <p>
 * Tous les items créés portent des ids déterministes, dérivés de l'IRI de la série / de l'opération :
 * une relance de l'init réécrit donc les mêmes items (RegisterOrReplace) au lieu d'en créer de
 * nouveaux. Cela vaut aussi pour les PhysicalInstances — dont les ids sont imposés via
 * {@link #physicalInstanceIds(String)} — sans quoi chaque relance laisserait les PI du tour
 * précédent en base, orphelines de StudyUnit et donc en double dans la recherche avancée.
 * <p>
 * For each operation it creates {@link #VARIANT_LABEL_WORDS}.size() StudyUnit variants (and one
 * PhysicalInstance each), and for each series the same number of Group variants — every variant
 * carrying a distinct, intentionally non-alphabetical label. This seeds enough differently-named
 * items to exercise the alphabetical ordering of the Group / StudyUnit listings.
 * <p>
 * StudyUnits must be created before Groups. If Groups are created first,
 * Colectica auto-creates empty stubs for referenced StudyUnits at Version 1,
 * and {@code RegisterOrReplace} with Version 1 cannot overwrite those stubs.
 */
@Configuration
@ConditionalOnProperty(name = "fr.insee.rmes.bauhaus.colectica.init", havingValue = "true")
public class LocalColecticaGroupInitConfiguration {

    static final String LARGE_CODE_LIST_ONLY_PROPERTY = "fr.insee.rmes.bauhaus.colectica.init-large-code-list-only";

    private static final Logger logger = LoggerFactory.getLogger(LocalColecticaGroupInitConfiguration.class);

    /**
     * Mots de libellé des variantes créées pour chaque série (Groups) et chaque opération
     * (StudyUnits). Ils sont volontairement DANS UN ORDRE NON ALPHABÉTIQUE afin que le tri
     * alphabétique de la feature à tester réordonne effectivement les éléments : à la création
     * les libellés arrivent dans l'ordre Zoulou, Alpha, Mike, Bravo, Yankee. Leur nombre fixe le
     * nombre de variantes générées par série et par opération.
     */
    static final List<String> VARIANT_LABEL_WORDS = List.of("Zoulou", "Alpha", "Mike", "Bravo", "Yankee");

    private static final String VARIANT_SEED_SEPARATOR = "#variant-";

    /**
     * Suffixes appended to a group variant's seed to derive the deterministic ids of its
     * LogicalProduct and (initially empty) CodeListScheme. Each group variant owns one of each,
     * exposing the Group → LogicalProduct → CodeListScheme chain.
     */
    private static final String LOGICAL_PRODUCT_SEED_SUFFIX = "#logicalproduct";

    private static final String CODE_LIST_SCHEME_SEED_SUFFIX = "#codelistscheme";

    /**
     * Suffix appended to a group variant's seed to derive the deterministic id of its (initially
     * empty) CategoryScheme. Filed, like the CodeListScheme, in the group's LogicalProduct.
     */
    private static final String CATEGORY_SCHEME_SEED_SUFFIX = "#categoryscheme";

    /**
     * Suffix appended to a group variant's seed to derive the deterministic id of its
     * ManagedRepresentationScheme. Filed, like the CodeListScheme, in the group's LogicalProduct.
     */
    private static final String MANAGED_REPRESENTATION_SCHEME_SEED_SUFFIX = "#managedrepresentationscheme";

    /**
     * Suffixes appended to a group variant's seed to derive the deterministic ids of its example of
     * sentinel values (cf. #1566) : the two categories (NSP/REF), their codes, the CodeList that
     * carries them, and the ManagedMissingValuesRepresentation that references the CodeList.
     */
    private static final String SENTINEL_CATEGORY_SEED_SUFFIX = "#sentinelcategory-";

    private static final String SENTINEL_CODE_SEED_SUFFIX = "#sentinelcode-";
    private static final String SENTINEL_CODE_LIST_SEED_SUFFIX = "#sentinelcodelist";
    private static final String SENTINEL_MMVR_SEED_SUFFIX = "#managedmissingvaluesrepresentation";

    /**
     * Suffixes appended to a <em>study unit</em> seed (l'IRI de l'opération et sa variante) pour
     * dériver les ids déterministes du LogicalProduct de cette StudyUnit et de sa VariableScheme
     * (initialement vide). Un LogicalProduct n'est classé que par une seule StudyUnit, exposant la
     * chaîne StudyUnit → LogicalProduct → VariableScheme.
     */
    private static final String STUDY_UNIT_LOGICAL_PRODUCT_SEED_SUFFIX = "#studyunitlogicalproduct";

    /**
     * Suffixes appended to a <em>study unit</em> seed pour dériver les ids déterministes de sa
     * PhysicalInstance, de la DataRelationship de celle-ci et de son LogicalRecord. Sans ces ids
     * imposés, {@code createPhysicalInstance} tire des UUID aléatoires : une relance de l'init
     * créerait alors de nouvelles PhysicalInstances et laisserait les précédentes en base, orphelines
     * (plus aucune StudyUnit ne les référence) — c'est-à-dire en double dans les écrans de recherche.
     */
    private static final String PHYSICAL_INSTANCE_SEED_SUFFIX = "#physicalinstance";

    private static final String DATA_RELATIONSHIP_SEED_SUFFIX = "#datarelationship";
    private static final String LOGICAL_RECORD_SEED_SUFFIX = "#logicalrecord";

    private static final String VARIABLE_SCHEME_SEED_SUFFIX = "#variablescheme";

    /**
     * Les ids Colectica déterministes des {@link #VARIANT_LABEL_WORDS} variantes dérivées d'une IRI.
     * La même formule de graine sert à la création (étapes 3a/3b) et à la dépréciation (étape 2),
     * pour que les deux portent exactement sur les mêmes objets.
     */
    static List<String> variantUuids(String iri) {
        List<String> ids = new ArrayList<>();
        for (int variant = 0; variant < VARIANT_LABEL_WORDS.size(); variant++) {
            ids.add(generateDeterministicUuid(iri + VARIANT_SEED_SEPARATOR + variant));
        }
        return ids;
    }

    @Bean
    @ConditionalOnProperty(name = LARGE_CODE_LIST_ONLY_PROPERTY, havingValue = "false", matchIfMissing = true)
    CommandLineRunner initColecticaGroups(
            GroupService groupService,
            StudyUnitService studyUnitService,
            DDIService ddiService,
            RepositoryPublicationReader repositoryPublicationReader,
            ColecticaConfiguration colecticaConfiguration,
            ColecticaClient colecticaClient,
            @Value("${fr.insee.rmes.bauhaus.baseGraph}") String baseGraph,
            @Value("${fr.insee.rmes.bauhaus.operations.graph}") String operationsGraph) {
        return args -> {
            logger.info("=== Initializing Colectica groups and study units from SPARQL ===");

            String defaultAgencyId = colecticaConfiguration.server().defaultAgencyId();
            String defaultLang = colecticaConfiguration.langs().getFirst();
            String versionResponsibility = colecticaConfiguration.server().versionResponsibility();

            // Step 1: Query the publication GraphDB repository for series and operations.
            // On lit le dépôt de publication (et non gestion) pour que les IRIs récupérées soient
            // en base de publication (http://id.insee.fr/...), donc cohérentes avec la clé de
            // recherche de l'endpoint GET /ddi/operation/{id}/fichiers.
            logger.info("Step 1: Querying publication GraphDB for series and operations");
            String graphUri = baseGraph + operationsGraph;
            List<SeriesWithOperations> seriesData = querySeriesAndOperations(repositoryPublicationReader, graphUri);
            logger.info("Found {} series", seriesData.size());

            // Step 2: Deprecate ONLY the groups and study units this init manipulates.
            // Les ids sont les mêmes ids déterministes (dérivés de l'IRI) que ceux utilisés à la
            // création (étapes 3a/3b) : on ne touche donc qu'aux objets que l'init va recréer, et
            // jamais aux Groups/StudyUnits d'autres séries présents dans Colectica.
            Set<String> manipulatedGroupIds = seriesData.stream()
                    .flatMap(series -> variantUuids(series.seriesIri()).stream())
                    .collect(Collectors.toSet());
            Set<String> manipulatedStudyUnitIds = seriesData.stream()
                    .flatMap(series -> series.operations().stream())
                    .flatMap(operation -> variantUuids(operation.operationIri()).stream())
                    .collect(Collectors.toSet());
            logger.info(
                    "Step 2: Deprecating {} manipulated group(s) and {} manipulated study unit(s)",
                    manipulatedGroupIds.size(),
                    manipulatedStudyUnitIds.size());
            groupService.deprecate(manipulatedGroupIds);
            studyUnitService.deprecate(manipulatedStudyUnitIds);

            // Vue d'ensemble : pour chaque série / operation, le Group / StudyUnit « logique » associé
            // (1 série → 1 groupe, 1 operation → 1 study unit). Les étapes 3a/3b créent ensuite
            // VARIANT_LABEL_WORDS.size() variantes de chacun, aux libellés distincts.
            logDdiAssociations(buildDdiAssociations(seriesData), defaultAgencyId);

            // Step 3: Create study units and groups
            // Step 3a: Create PhysicalInstances and StudyUnits FIRST so they exist with full content
            // before Groups reference them. PhysicalInstances are created before StudyUnits so that
            // StudyUnits can embed a PhysicalInstanceReference pointing to the already-created PI.
            logger.info("Step 3a: Creating physical instances and study units in Colectica FIRST");
            int groupsCreated = 0;
            int studyUnitsCreated = 0;
            int physicalInstancesCreated = 0;

            for (SeriesWithOperations series : seriesData) {
                for (OperationInfo operation : series.operations()) {
                    // Une StudyUnit (et sa PhysicalInstance) par variante, aux libellés distincts.
                    for (int variant = 0; variant < VARIANT_LABEL_WORDS.size(); variant++) {
                        String variantWord = VARIANT_LABEL_WORDS.get(variant);
                        try {
                            String studyUnitSeed = operation.operationIri() + VARIANT_SEED_SEPARATOR + variant;
                            String studyUnitId = generateDeterministicUuid(studyUnitSeed);
                            String studyUnitLabel = operation.operationLabel() + " " + variantWord + " Study Unit";
                            String versionDate = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

                            // Le LogicalProduct de cette StudyUnit (et sa VariableScheme, initialement
                            // vide), créés AVANT elle pour que Colectica ne fabrique pas de stubs vides
                            // des items référencés (même contrainte d'ordre que pour les Groups).
                            Reference studyUnitLogicalProductRef = createStudyUnitLogicalProduct(
                                    ddiService,
                                    studyUnitSeed,
                                    operation.operationLabel() + " " + variantWord,
                                    defaultAgencyId,
                                    defaultLang);

                            Ddi4StudyUnit studyUnit = new Ddi4StudyUnit(
                                    Ddi4StudyUnit.TYPE_NAME,
                                    CogsDate.ofDateTime(versionDate),
                                    "urn:ddi:%s:%s:1".formatted(defaultAgencyId, studyUnitId),
                                    defaultAgencyId,
                                    studyUnitId,
                                    "1",
                                    new Citation(LangStrings.of(defaultLang, studyUnitLabel)),
                                    operation.operationIri(),
                                    null,
                                    List.of(studyUnitLogicalProductRef));

                            logger.info(
                                    "Creating study unit: operationId={}, uri={}, variant={}, generatedUuid={}, label='{}'",
                                    operation.operationId(),
                                    operation.operationIri(),
                                    variantWord,
                                    studyUnitId,
                                    studyUnitLabel);
                            studyUnitService.createOrUpdate(studyUnit);
                            studyUnitsCreated++;
                            logger.info(
                                    "Study unit created successfully: operationId={}, variant={}",
                                    operation.operationId(),
                                    variantWord);

                            String physicalInstanceLabel =
                                    operation.operationLabel() + " " + variantWord + " Physical Instance";
                            logger.info(
                                    "Creating physical instance: operationId={}, label='{}'",
                                    operation.operationId(),
                                    physicalInstanceLabel);
                            Ddi4Response piResponse = ddiService.createPhysicalInstance(
                                    new CreatePhysicalInstanceRequest(
                                            physicalInstanceLabel, physicalInstanceLabel, null, null, null, null, null),
                                    physicalInstanceIds(studyUnitSeed));
                            Ddi4PhysicalInstance pi =
                                    piResponse.physicalInstance().getFirst();
                            studyUnitService.addPhysicalInstance(
                                    studyUnit, Reference.of(pi.agency(), pi.id(), pi.version(), "PhysicalInstance"));
                            physicalInstancesCreated++;
                            logger.info(
                                    "Physical instance created and linked to study unit: operationId={}, variant={}, piId={}",
                                    operation.operationId(),
                                    variantWord,
                                    pi.id());
                        } catch (Exception e) {
                            logger.error(
                                    "Failed to create study unit or physical instance for operation: id={}, uri={}, variant={}",
                                    operation.operationId(),
                                    operation.operationIri(),
                                    variantWord,
                                    e);
                        }
                    }
                }
            }

            // Step 3b: Create Groups AFTER StudyUnits
            // Groups contain StudyUnitReferences pointing to the StudyUnits created above.
            // Since the StudyUnits already exist, Colectica won't create empty stubs.
            logger.info("Step 3b: Creating groups in Colectica AFTER study units");

            for (SeriesWithOperations series : seriesData) {
                // Un Group par variante, aux libellés distincts, référençant la StudyUnit de même variante.
                for (int variant = 0; variant < VARIANT_LABEL_WORDS.size(); variant++) {
                    String variantWord = VARIANT_LABEL_WORDS.get(variant);
                    try {
                        String groupId =
                                generateDeterministicUuid(series.seriesIri() + VARIANT_SEED_SEPARATOR + variant);
                        String groupLabel = series.seriesLabel() + " " + variantWord + " Group";
                        String versionDate = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

                        // Create the group's (initially empty) CodeListScheme and CategoryScheme and the
                        // LogicalProduct that files them, BEFORE the group, so Colectica does not auto-create
                        // empty stubs for the items the group references (same ordering constraint as study
                        // units above).
                        // Exemple de valeurs sentinelles (cf. #1566) : créé AVANT les schemes qui le
                        // classent, pour que Colectica ne fabrique pas de stubs des items référencés.
                        String variantSeed = series.seriesIri() + VARIANT_SEED_SEPARATOR + variant;
                        SentinelValuesExample sentinelExample = createSentinelValuesExample(
                                ddiService, variantSeed, groupLabel, defaultAgencyId, defaultLang, versionDate);

                        String codeListSchemeId = generateDeterministicUuid(
                                series.seriesIri() + VARIANT_SEED_SEPARATOR + variant + CODE_LIST_SCHEME_SEED_SUFFIX);
                        Ddi4CodeListScheme codeListScheme = new Ddi4CodeListScheme(
                                Ddi4CodeListScheme.TYPE_NAME,
                                CogsDate.ofDateTime(versionDate),
                                "urn:ddi:%s:%s:1".formatted(defaultAgencyId, codeListSchemeId),
                                defaultAgencyId,
                                codeListSchemeId,
                                "1",
                                LangStrings.of(defaultLang, groupLabel + " Code List Scheme"),
                                List.of(sentinelExample.codeListReference()));
                        logger.info("Creating code list scheme: id={}, variant={}", codeListSchemeId, variantWord);
                        ddiService.createCodeListScheme(codeListScheme);

                        String categorySchemeId = generateDeterministicUuid(
                                series.seriesIri() + VARIANT_SEED_SEPARATOR + variant + CATEGORY_SCHEME_SEED_SUFFIX);
                        Ddi4CategoryScheme categoryScheme = new Ddi4CategoryScheme(
                                Ddi4CategoryScheme.TYPE_NAME,
                                CogsDate.ofDateTime(versionDate),
                                "urn:ddi:%s:%s:1".formatted(defaultAgencyId, categorySchemeId),
                                defaultAgencyId,
                                categorySchemeId,
                                "1",
                                LangStrings.of(defaultLang, groupLabel + " Category Scheme"),
                                sentinelExample.categoryReferences());
                        logger.info("Creating category scheme: id={}, variant={}", categorySchemeId, variantWord);
                        ddiService.createCategoryScheme(categoryScheme);

                        String managedRepresentationSchemeId = generateDeterministicUuid(series.seriesIri()
                                + VARIANT_SEED_SEPARATOR
                                + variant
                                + MANAGED_REPRESENTATION_SCHEME_SEED_SUFFIX);
                        Ddi4ManagedRepresentationScheme managedRepresentationScheme =
                                new Ddi4ManagedRepresentationScheme(
                                        Ddi4ManagedRepresentationScheme.TYPE_NAME,
                                        CogsDate.ofDateTime(versionDate),
                                        "urn:ddi:%s:%s:1".formatted(defaultAgencyId, managedRepresentationSchemeId),
                                        defaultAgencyId,
                                        managedRepresentationSchemeId,
                                        "1",
                                        LangStrings.of(defaultLang, groupLabel + " Managed Representation Scheme"),
                                        List.of(sentinelExample.managedMissingValuesRepresentationReference()));
                        logger.info(
                                "Creating managed representation scheme: id={}, variant={}",
                                managedRepresentationSchemeId,
                                variantWord);
                        ddiService.createManagedRepresentationScheme(managedRepresentationScheme);

                        String logicalProductId = generateDeterministicUuid(
                                series.seriesIri() + VARIANT_SEED_SEPARATOR + variant + LOGICAL_PRODUCT_SEED_SUFFIX);
                        Ddi4LogicalProduct logicalProduct = new Ddi4LogicalProduct(
                                Ddi4LogicalProduct.TYPE_NAME,
                                CogsDate.ofDateTime(versionDate),
                                "urn:ddi:%s:%s:1".formatted(defaultAgencyId, logicalProductId),
                                defaultAgencyId,
                                logicalProductId,
                                "1",
                                LangStrings.of(defaultLang, groupLabel + " Logical Product"),
                                List.of(Reference.of(defaultAgencyId, codeListSchemeId, "1", "CodeListScheme")),
                                List.of(Reference.of(defaultAgencyId, categorySchemeId, "1", "CategoryScheme")),
                                null,
                                List.of(Reference.of(
                                        defaultAgencyId,
                                        managedRepresentationSchemeId,
                                        "1",
                                        "ManagedRepresentationScheme")));
                        logger.info(
                                "Creating logical product: id={}, variant={}, codeListScheme={}, categoryScheme={}, managedRepresentationScheme={}",
                                logicalProductId,
                                variantWord,
                                codeListSchemeId,
                                categorySchemeId,
                                managedRepresentationSchemeId);
                        ddiService.createLogicalProduct(logicalProduct);

                        final int currentVariant = variant;
                        List<Reference> studyUnitRefs = series.operations().stream()
                                .map(op -> Reference.of(
                                        defaultAgencyId,
                                        generateDeterministicUuid(
                                                op.operationIri() + VARIANT_SEED_SEPARATOR + currentVariant),
                                        "1",
                                        "StudyUnit"))
                                .toList();

                        Ddi4Group group = new Ddi4Group(
                                Ddi4Group.TYPE_NAME,
                                CogsDate.ofDateTime(versionDate),
                                "urn:ddi:%s:%s:1".formatted(defaultAgencyId, groupId),
                                defaultAgencyId,
                                groupId,
                                "1",
                                versionResponsibility,
                                new Citation(LangStrings.of(defaultLang, groupLabel)),
                                studyUnitRefs,
                                List.of(series.seriesIri()),
                                "insee:StatisticalOperationSeries",
                                List.of(Reference.of(defaultAgencyId, logicalProductId, "1", "LogicalProduct")));

                        logger.info(
                                "Creating group: id={}, uri={}, variant={}, label='{}', operations={}",
                                series.seriesId(),
                                series.seriesIri(),
                                variantWord,
                                groupLabel,
                                series.operations().size());
                        groupService.createOrUpdate(group);
                        groupsCreated++;
                    } catch (Exception e) {
                        logger.error(
                                "Failed to create group for series: id={}, variant={}",
                                series.seriesId(),
                                variantWord,
                                e);
                    }
                }
            }

            logger.info(
                    "=== Colectica initialization complete: {} groups, {} study units, {} physical instances created ===",
                    groupsCreated,
                    studyUnitsCreated,
                    physicalInstancesCreated);

            // Step 3c: Create an example PhysicalInstance whose Code variable references a code list
            // that does not exist. Ce cas ne devrait jamais arriver en conditions normales, mais il
            // permet de reproduire / valider le message d'erreur explicite côté front (la variable X
            // référence la liste de codes Y qui n'existe pas).
            logger.info("Step 3c: Creating example PhysicalInstance with a variable referencing a missing code list");
            createMissingCodeListExample(ddiService, defaultAgencyId, defaultLang);

            // Step 4: Verify items in Colectica by querying back
            logger.info("Step 4: Verifying created items in Colectica via _query");
            verifyItemsInColectica(
                    colecticaClient, colecticaConfiguration.server().itemTypes());
        };
    }

    /**
     * Graine des ids déterministes de l'exemple « StudyUnit en deux versions » (cf. la duplication
     * des lignes de recherche avancée) : un groupe, une StudyUnit enregistrée en version 1 puis en
     * version 2, et une PhysicalInstance très basique référencée par les deux versions.
     */
    static final String VERSIONED_EXAMPLE_STUDY_UNIT_SEED = "example:studyunit:two-versions";

    private static final String VERSIONED_EXAMPLE_GROUP_SEED = "example:group:two-versions";

    /** Libellé de la PhysicalInstance basique portée par les deux versions de la StudyUnit. */
    static final String VERSIONED_EXAMPLE_PHYSICAL_INSTANCE_LABEL = "EXEMPLE - PI d'une study unit en 2 versions";

    /** Graine des ids déterministes de la PhysicalInstance d'exemple « liste de codes inexistante ». */
    static final String MISSING_CODE_LIST_EXAMPLE_SEED = "example:physicalinstance:missing-code-list";

    /**
     * Exemple de données volontairement versionnées : un Group → une StudyUnit enregistrée en
     * version 1 <em>puis</em> en version 2 → une PhysicalInstance très basique, référencée à
     * l'identique par les deux versions de la StudyUnit.
     * <p>
     * Il sert à reproduire, sur un jeu de données local, ce que l'on observe sur les environnements
     * où les items ont été versionnés : la descente Group → StudyUnit → PhysicalInstance de la
     * recherche avancée passe par {@code _query/relationship/.../descriptions}, qui renvoie une
     * description par relation <em>versionnée</em> et non une par item — la même PhysicalInstance
     * ressort donc plusieurs fois.
     * <p>
     * Volontairement indépendant de {@link #initColecticaGroups} (il ne dérive de aucune série ni
     * opération SPARQL) : ses ids sont déterministes, donc l'init reste rejouable.
     */
    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    @ConditionalOnProperty(name = LARGE_CODE_LIST_ONLY_PROPERTY, havingValue = "false", matchIfMissing = true)
    CommandLineRunner initColecticaVersionedStudyUnitExample(
            GroupService groupService,
            StudyUnitService studyUnitService,
            DDIService ddiService,
            ColecticaConfiguration colecticaConfiguration) {
        return args -> {
            logger.info("=== Creating the example study unit in two versions with a basic physical instance ===");

            String defaultAgencyId = colecticaConfiguration.server().defaultAgencyId();
            String defaultLang = colecticaConfiguration.langs().getFirst();
            String versionResponsibility = colecticaConfiguration.server().versionResponsibility();
            String versionDate = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

            try {
                // La PhysicalInstance d'abord : les deux versions de la StudyUnit la référencent, et
                // Colectica ne doit pas en fabriquer un stub vide.
                Ddi4Response piResponse = ddiService.createPhysicalInstance(
                        new CreatePhysicalInstanceRequest(
                                VERSIONED_EXAMPLE_PHYSICAL_INSTANCE_LABEL,
                                VERSIONED_EXAMPLE_PHYSICAL_INSTANCE_LABEL,
                                null,
                                null,
                                null,
                                null,
                                null),
                        physicalInstanceIds(VERSIONED_EXAMPLE_STUDY_UNIT_SEED));
                Ddi4PhysicalInstance physicalInstance =
                        piResponse.physicalInstance().getFirst();
                Reference physicalInstanceReference = Reference.of(
                        physicalInstance.agency(),
                        physicalInstance.id(),
                        physicalInstance.version(),
                        "PhysicalInstance");
                logger.info(
                        "Example physical instance created: {}/{}", physicalInstance.agency(), physicalInstance.id());

                String studyUnitId = generateDeterministicUuid(VERSIONED_EXAMPLE_STUDY_UNIT_SEED);
                for (String version : List.of("1", "2")) {
                    Ddi4StudyUnit studyUnit = new Ddi4StudyUnit(
                            Ddi4StudyUnit.TYPE_NAME,
                            CogsDate.ofDateTime(versionDate),
                            "urn:ddi:%s:%s:%s".formatted(defaultAgencyId, studyUnitId, version),
                            defaultAgencyId,
                            studyUnitId,
                            version,
                            new Citation(LangStrings.of(
                                    defaultLang, "EXEMPLE - study unit en 2 versions (v" + version + ")")),
                            null,
                            List.of(physicalInstanceReference),
                            null);
                    logger.info("Creating the example study unit: id={}, version={}", studyUnitId, version);
                    studyUnitService.createOrUpdate(studyUnit);
                }

                // Le groupe : sans lui la PhysicalInstance serait « orpheline » et n'apparaîtrait
                // qu'une fois dans la recherche avancée, qui descend depuis les groupes.
                String groupId = generateDeterministicUuid(VERSIONED_EXAMPLE_GROUP_SEED);
                Ddi4Group group = new Ddi4Group(
                        Ddi4Group.TYPE_NAME,
                        CogsDate.ofDateTime(versionDate),
                        "urn:ddi:%s:%s:1".formatted(defaultAgencyId, groupId),
                        defaultAgencyId,
                        groupId,
                        "1",
                        versionResponsibility,
                        new Citation(LangStrings.of(defaultLang, "EXEMPLE - groupe de la study unit en 2 versions")),
                        List.of(Reference.of(defaultAgencyId, studyUnitId, "1", "StudyUnit")),
                        List.of(),
                        "insee:StatisticalOperationSeries",
                        null);
                logger.info("Creating the example group: id={}, studyUnit={}", groupId, studyUnitId);
                groupService.createOrUpdate(group);
            } catch (Exception e) {
                logger.error("Failed to create the example study unit in two versions", e);
            }
        };
    }

    /**
     * Graines des ids déterministes de l'exemple « StudyUnit déplacée d'un groupe à un autre » : la
     * StudyUnit et sa PhysicalInstance, le groupe d'origine et le groupe de destination.
     */
    static final String MOVED_EXAMPLE_STUDY_UNIT_SEED = "example:studyunit:moved-between-groups";

    static final String MOVED_EXAMPLE_GROUP_1_SEED = "example:group:moved-study-unit-source";

    static final String MOVED_EXAMPLE_GROUP_2_SEED = "example:group:moved-study-unit-target";

    /**
     * Exemple d'une StudyUnit déplacée d'un groupe à un autre : un Group 1 (v1) → une StudyUnit →
     * une PhysicalInstance, puis un Group 2 (v1) qui reçoit la StudyUnit, et enfin le Group 1
     * enregistré en version 2 <em>sans</em> StudyUnit.
     * <p>
     * La version 1 du Group 1 référence toujours la StudyUnit : ce jeu de données reproduit ce que
     * l'on observe quand un rattachement a été retiré par une nouvelle version, et non effacé.
     * <p>
     * Volontairement indépendant de {@link #initColecticaGroups} : ses ids sont déterministes, donc
     * l'init reste rejouable.
     */
    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    @ConditionalOnProperty(name = LARGE_CODE_LIST_ONLY_PROPERTY, havingValue = "false", matchIfMissing = true)
    CommandLineRunner initColecticaMovedStudyUnitExample(
            GroupService groupService,
            StudyUnitService studyUnitService,
            DDIService ddiService,
            ColecticaConfiguration colecticaConfiguration) {
        return args -> {
            logger.info("=== Creating the example study unit moved from a first group to a second group ===");

            String defaultAgencyId = colecticaConfiguration.server().defaultAgencyId();
            String defaultLang = colecticaConfiguration.langs().getFirst();
            String versionResponsibility = colecticaConfiguration.server().versionResponsibility();
            String versionDate = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

            try {
                String physicalInstanceLabel = "EXEMPLE - PI d'une study unit déplacée de groupe";
                Ddi4Response piResponse = ddiService.createPhysicalInstance(
                        new CreatePhysicalInstanceRequest(
                                physicalInstanceLabel, physicalInstanceLabel, null, null, null, null, null),
                        physicalInstanceIds(MOVED_EXAMPLE_STUDY_UNIT_SEED));
                Ddi4PhysicalInstance physicalInstance =
                        piResponse.physicalInstance().getFirst();
                Reference physicalInstanceReference = Reference.of(
                        physicalInstance.agency(),
                        physicalInstance.id(),
                        physicalInstance.version(),
                        "PhysicalInstance");

                String studyUnitId = generateDeterministicUuid(MOVED_EXAMPLE_STUDY_UNIT_SEED);
                studyUnitService.createOrUpdate(new Ddi4StudyUnit(
                        Ddi4StudyUnit.TYPE_NAME,
                        CogsDate.ofDateTime(versionDate),
                        "urn:ddi:%s:%s:1".formatted(defaultAgencyId, studyUnitId),
                        defaultAgencyId,
                        studyUnitId,
                        "1",
                        new Citation(LangStrings.of(defaultLang, "EXEMPLE - study unit déplacée de groupe")),
                        null,
                        List.of(physicalInstanceReference),
                        null));
                List<Reference> studyUnitRefs = List.of(Reference.of(defaultAgencyId, studyUnitId, "1", "StudyUnit"));

                String group1Id = generateDeterministicUuid(MOVED_EXAMPLE_GROUP_1_SEED);
                String group1Label = "EXEMPLE - groupe d'origine de la study unit déplacée";
                String group2Id = generateDeterministicUuid(MOVED_EXAMPLE_GROUP_2_SEED);
                String group2Label = "EXEMPLE - groupe de destination de la study unit déplacée";

                logger.info("Creating the example source group: id={}, studyUnit={}", group1Id, studyUnitId);
                groupService.createOrUpdate(movedExampleGroup(
                        defaultAgencyId,
                        group1Id,
                        "1",
                        versionDate,
                        versionResponsibility,
                        defaultLang,
                        group1Label,
                        studyUnitRefs));
                logger.info("Creating the example target group: id={}, studyUnit={}", group2Id, studyUnitId);
                groupService.createOrUpdate(movedExampleGroup(
                        defaultAgencyId,
                        group2Id,
                        "1",
                        versionDate,
                        versionResponsibility,
                        defaultLang,
                        group2Label,
                        studyUnitRefs));
                // La StudyUnit quitte le groupe d'origine par une nouvelle version : la v1 la garde.
                logger.info("Removing the study unit from the example source group: id={}, version=2", group1Id);
                groupService.createOrUpdate(movedExampleGroup(
                        defaultAgencyId,
                        group1Id,
                        "2",
                        versionDate,
                        versionResponsibility,
                        defaultLang,
                        group1Label,
                        List.of()));
            } catch (Exception e) {
                logger.error("Failed to create the example study unit moved between groups", e);
            }
        };
    }

    private static Ddi4Group movedExampleGroup(
            String agencyId,
            String groupId,
            String version,
            String versionDate,
            String versionResponsibility,
            String lang,
            String label,
            List<Reference> studyUnitRefs) {
        return new Ddi4Group(
                Ddi4Group.TYPE_NAME,
                CogsDate.ofDateTime(versionDate),
                "urn:ddi:%s:%s:%s".formatted(agencyId, groupId, version),
                agencyId,
                groupId,
                version,
                versionResponsibility,
                new Citation(LangStrings.of(lang, label)),
                studyUnitRefs,
                List.of(),
                "insee:StatisticalOperationSeries",
                null);
    }

    /** Graines des ids déterministes de l'exemple « StudyUnit en 6 versions ». */
    static final String SIX_VERSIONS_EXAMPLE_STUDY_UNIT_SEED = "example:studyunit:six-versions";

    private static final String SIX_VERSIONS_EXAMPLE_GROUP_SEED = "example:group:six-versions";

    private static final List<String> SIX_VERSIONS = List.of("1", "2", "3", "4", "5", "6");

    /**
     * Exemple de données volontairement versionnées, côté variables : un Group → une StudyUnit
     * enregistrée en versions 1 à 6 → une PhysicalInstance, chaque version de la StudyUnit
     * référençant le <em>même</em> LogicalProduct (et sa VariableScheme).
     * <p>
     * Il reproduit l'erreur observée sur « Base permanente des équipements 2024 » : ranger une
     * variable de la PhysicalInstance passe par la recherche des LogicalProducts de la StudyUnit via
     * {@code bysubject}, qui renvoie une description par relation <em>versionnée</em> — le même
     * LogicalProduct ressort donc 6 fois, et le save refuse « 6 LogicalProducts : un seul est
     * attendu ».
     * <p>
     * Indépendant de {@link #initColecticaGroups} : ids déterministes, donc l'init reste rejouable.
     */
    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    @ConditionalOnProperty(name = LARGE_CODE_LIST_ONLY_PROPERTY, havingValue = "false", matchIfMissing = true)
    CommandLineRunner initColecticaSixVersionsStudyUnitExample(
            GroupService groupService,
            StudyUnitService studyUnitService,
            DDIService ddiService,
            ColecticaConfiguration colecticaConfiguration) {
        return args -> {
            logger.info("=== Creating the example study unit in six versions sharing one logical product ===");

            String defaultAgencyId = colecticaConfiguration.server().defaultAgencyId();
            String defaultLang = colecticaConfiguration.langs().getFirst();
            String versionResponsibility = colecticaConfiguration.server().versionResponsibility();
            String versionDate = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

            try {
                // LogicalProduct + VariableScheme, puis la PI, puis les versions de la StudyUnit qui
                // les référencent — dans cet ordre, pour que Colectica ne fabrique pas de stubs.
                Reference logicalProductRef = createStudyUnitLogicalProduct(
                        ddiService,
                        SIX_VERSIONS_EXAMPLE_STUDY_UNIT_SEED,
                        "EXEMPLE - study unit en 6 versions",
                        defaultAgencyId,
                        defaultLang);

                String physicalInstanceLabel = "EXEMPLE - PI d'une study unit en 6 versions";
                Ddi4Response piResponse = ddiService.createPhysicalInstance(
                        new CreatePhysicalInstanceRequest(
                                physicalInstanceLabel, physicalInstanceLabel, null, null, null, null, null),
                        physicalInstanceIds(SIX_VERSIONS_EXAMPLE_STUDY_UNIT_SEED));
                Ddi4PhysicalInstance physicalInstance =
                        piResponse.physicalInstance().getFirst();
                Reference physicalInstanceReference = Reference.of(
                        physicalInstance.agency(),
                        physicalInstance.id(),
                        physicalInstance.version(),
                        "PhysicalInstance");

                String studyUnitId = generateDeterministicUuid(SIX_VERSIONS_EXAMPLE_STUDY_UNIT_SEED);
                for (String version : SIX_VERSIONS) {
                    Ddi4StudyUnit studyUnit = new Ddi4StudyUnit(
                            Ddi4StudyUnit.TYPE_NAME,
                            CogsDate.ofDateTime(versionDate),
                            "urn:ddi:%s:%s:%s".formatted(defaultAgencyId, studyUnitId, version),
                            defaultAgencyId,
                            studyUnitId,
                            version,
                            new Citation(LangStrings.of(
                                    defaultLang, "EXEMPLE - study unit en 6 versions (v" + version + ")")),
                            null,
                            List.of(physicalInstanceReference),
                            List.of(logicalProductRef));
                    logger.info("Creating the example study unit: id={}, version={}", studyUnitId, version);
                    studyUnitService.createOrUpdate(studyUnit);
                }

                String groupId = generateDeterministicUuid(SIX_VERSIONS_EXAMPLE_GROUP_SEED);
                Ddi4Group group = new Ddi4Group(
                        Ddi4Group.TYPE_NAME,
                        CogsDate.ofDateTime(versionDate),
                        "urn:ddi:%s:%s:1".formatted(defaultAgencyId, groupId),
                        defaultAgencyId,
                        groupId,
                        "1",
                        versionResponsibility,
                        new Citation(LangStrings.of(defaultLang, "EXEMPLE - groupe de la study unit en 6 versions")),
                        List.of(Reference.of(defaultAgencyId, studyUnitId, "1", "StudyUnit")),
                        List.of(),
                        "insee:StatisticalOperationSeries",
                        null);
                logger.info("Creating the example group: id={}, studyUnit={}", groupId, studyUnitId);
                groupService.createOrUpdate(group);
            } catch (Exception e) {
                logger.error("Failed to create the example study unit in six versions", e);
            }
        };
    }

    /** Graine des ids déterministes de l'exemple « Group et StudyUnit sans LogicalProduct ». */
    static final String WITHOUT_LOGICAL_PRODUCT_EXAMPLE_STUDY_UNIT_SEED = "example:studyunit:without-logical-product";

    private static final String WITHOUT_LOGICAL_PRODUCT_EXAMPLE_GROUP_SEED = "example:group:without-logical-product";

    /**
     * Exemple de données volontairement incomplet : un Group → une StudyUnit → une PhysicalInstance,
     * sans aucun LogicalProduct ni scheme, ni côté Group ni côté StudyUnit.
     * <p>
     * Le save d'une PhysicalInstance ne crée plus de LogicalProduct ni de scheme à la volée : il
     * refuse (409, {@code MissingSchemeException}) quand le parent n'expose pas le scheme attendu.
     * Cet exemple permet de reproduire les deux erreurs en local et de vérifier leur affichage côté
     * front : ajouter une variable à la PhysicalInstance (StudyUnit sans LogicalProduct), ou une
     * liste de codes, une catégorie ou une valeur sentinelle (Group sans CodeListScheme…).
     * <p>
     * Indépendant de {@link #initColecticaGroups} : ids déterministes, donc l'init reste rejouable.
     */
    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    @ConditionalOnProperty(name = LARGE_CODE_LIST_ONLY_PROPERTY, havingValue = "false", matchIfMissing = true)
    CommandLineRunner initColecticaWithoutLogicalProductExample(
            GroupService groupService,
            StudyUnitService studyUnitService,
            DDIService ddiService,
            ColecticaConfiguration colecticaConfiguration) {
        return args -> {
            logger.info("=== Creating the example group and study unit without logical product ===");

            String defaultAgencyId = colecticaConfiguration.server().defaultAgencyId();
            String defaultLang = colecticaConfiguration.langs().getFirst();
            String versionResponsibility = colecticaConfiguration.server().versionResponsibility();
            String versionDate = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

            try {
                // La PhysicalInstance d'abord, puis la StudyUnit qui la référence, puis le Group :
                // Colectica ne doit pas fabriquer de stubs vides des items référencés.
                String physicalInstanceLabel = "EXEMPLE - PI d'une study unit sans LogicalProduct";
                Ddi4Response piResponse = ddiService.createPhysicalInstance(
                        new CreatePhysicalInstanceRequest(
                                physicalInstanceLabel, physicalInstanceLabel, null, null, null, null, null),
                        physicalInstanceIds(WITHOUT_LOGICAL_PRODUCT_EXAMPLE_STUDY_UNIT_SEED));
                Ddi4PhysicalInstance physicalInstance =
                        piResponse.physicalInstance().getFirst();

                String studyUnitId = generateDeterministicUuid(WITHOUT_LOGICAL_PRODUCT_EXAMPLE_STUDY_UNIT_SEED);
                Ddi4StudyUnit studyUnit = new Ddi4StudyUnit(
                        Ddi4StudyUnit.TYPE_NAME,
                        CogsDate.ofDateTime(versionDate),
                        "urn:ddi:%s:%s:1".formatted(defaultAgencyId, studyUnitId),
                        defaultAgencyId,
                        studyUnitId,
                        "1",
                        new Citation(LangStrings.of(defaultLang, "EXEMPLE - study unit sans LogicalProduct")),
                        null,
                        List.of(Reference.of(
                                physicalInstance.agency(),
                                physicalInstance.id(),
                                physicalInstance.version(),
                                "PhysicalInstance")),
                        null);
                logger.info("Creating the example study unit without logical product: id={}", studyUnitId);
                studyUnitService.createOrUpdate(studyUnit);

                String groupId = generateDeterministicUuid(WITHOUT_LOGICAL_PRODUCT_EXAMPLE_GROUP_SEED);
                Ddi4Group group = new Ddi4Group(
                        Ddi4Group.TYPE_NAME,
                        CogsDate.ofDateTime(versionDate),
                        "urn:ddi:%s:%s:1".formatted(defaultAgencyId, groupId),
                        defaultAgencyId,
                        groupId,
                        "1",
                        versionResponsibility,
                        new Citation(LangStrings.of(defaultLang, "EXEMPLE - groupe sans LogicalProduct")),
                        List.of(Reference.of(defaultAgencyId, studyUnitId, "1", "StudyUnit")),
                        List.of(),
                        "insee:StatisticalOperationSeries",
                        null);
                logger.info(
                        "Creating the example group without logical product: id={}, studyUnit={}",
                        groupId,
                        studyUnitId);
                groupService.createOrUpdate(group);
            } catch (Exception e) {
                logger.error("Failed to create the example group and study unit without logical product", e);
            }
        };
    }

    /** Graines des ids déterministes de l'exemple « Group et StudyUnit dont le LogicalProduct n'existe pas ». */
    static final String DANGLING_LOGICAL_PRODUCT_EXAMPLE_STUDY_UNIT_SEED = "example:studyunit:dangling-logical-product";

    static final String DANGLING_LOGICAL_PRODUCT_EXAMPLE_GROUP_SEED = "example:group:dangling-logical-product";

    /** Graines des ids déterministes des exemples « Group dont le LogicalProduct n'expose pas tous ses schemes ». */
    static final String WITHOUT_CATEGORY_SCHEME_EXAMPLE_GROUP_SEED = "example:group:without-category-scheme";

    static final String WITHOUT_MANAGED_REPRESENTATION_SCHEME_EXAMPLE_GROUP_SEED =
            "example:group:without-managed-representation-scheme";

    private static final String EXAMPLE_STUDY_UNIT_SEED_SUFFIX = "#studyunit";

    /**
     * Exemple de données volontairement incohérent : un Group → une StudyUnit → une PhysicalInstance,
     * où le Group comme la StudyUnit référencent un LogicalProduct qui n'a jamais été créé.
     * <p>
     * À la différence de {@link #initColecticaWithoutLogicalProductExample} (aucune référence), la
     * référence est bien là mais pointe dans le vide — ou vers le stub vide que Colectica fabrique
     * pour un item référencé inconnu. Il permet de vérifier le comportement de l'écran et du save
     * d'une PhysicalInstance face à un LogicalProduct introuvable ou sans aucun scheme.
     * <p>
     * Indépendant de {@link #initColecticaGroups} : ids déterministes, donc l'init reste rejouable.
     */
    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    @ConditionalOnProperty(name = LARGE_CODE_LIST_ONLY_PROPERTY, havingValue = "false", matchIfMissing = true)
    CommandLineRunner initColecticaDanglingLogicalProductExample(
            GroupService groupService,
            StudyUnitService studyUnitService,
            DDIService ddiService,
            ColecticaConfiguration colecticaConfiguration) {
        return args -> {
            logger.info("=== Creating the example group and study unit referencing missing logical products ===");

            String defaultAgencyId = colecticaConfiguration.server().defaultAgencyId();
            String defaultLang = colecticaConfiguration.langs().getFirst();
            String versionResponsibility = colecticaConfiguration.server().versionResponsibility();
            String versionDate = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

            try {
                String physicalInstanceLabel = "EXEMPLE - PI d'une study unit dont le LogicalProduct n'existe pas";
                Ddi4Response piResponse = ddiService.createPhysicalInstance(
                        new CreatePhysicalInstanceRequest(
                                physicalInstanceLabel, physicalInstanceLabel, null, null, null, null, null),
                        physicalInstanceIds(DANGLING_LOGICAL_PRODUCT_EXAMPLE_STUDY_UNIT_SEED));
                Ddi4PhysicalInstance physicalInstance =
                        piResponse.physicalInstance().getFirst();

                // Ces LogicalProducts ne sont volontairement jamais créés.
                String studyUnitLogicalProductId = generateDeterministicUuid(
                        DANGLING_LOGICAL_PRODUCT_EXAMPLE_STUDY_UNIT_SEED + LOGICAL_PRODUCT_SEED_SUFFIX);
                String groupLogicalProductId = generateDeterministicUuid(
                        DANGLING_LOGICAL_PRODUCT_EXAMPLE_GROUP_SEED + LOGICAL_PRODUCT_SEED_SUFFIX);

                String studyUnitId = generateDeterministicUuid(DANGLING_LOGICAL_PRODUCT_EXAMPLE_STUDY_UNIT_SEED);
                Ddi4StudyUnit studyUnit = new Ddi4StudyUnit(
                        Ddi4StudyUnit.TYPE_NAME,
                        CogsDate.ofDateTime(versionDate),
                        "urn:ddi:%s:%s:1".formatted(defaultAgencyId, studyUnitId),
                        defaultAgencyId,
                        studyUnitId,
                        "1",
                        new Citation(LangStrings.of(
                                defaultLang, "EXEMPLE - study unit dont le LogicalProduct n'existe pas")),
                        null,
                        List.of(Reference.of(
                                physicalInstance.agency(),
                                physicalInstance.id(),
                                physicalInstance.version(),
                                "PhysicalInstance")),
                        List.of(Reference.of(defaultAgencyId, studyUnitLogicalProductId, "1", "LogicalProduct")));
                logger.info(
                        "Creating the example study unit referencing a missing logical product: id={}, logicalProduct={}",
                        studyUnitId,
                        studyUnitLogicalProductId);
                studyUnitService.createOrUpdate(studyUnit);

                String groupId = generateDeterministicUuid(DANGLING_LOGICAL_PRODUCT_EXAMPLE_GROUP_SEED);
                Ddi4Group group = new Ddi4Group(
                        Ddi4Group.TYPE_NAME,
                        CogsDate.ofDateTime(versionDate),
                        "urn:ddi:%s:%s:1".formatted(defaultAgencyId, groupId),
                        defaultAgencyId,
                        groupId,
                        "1",
                        versionResponsibility,
                        new Citation(
                                LangStrings.of(defaultLang, "EXEMPLE - groupe dont le LogicalProduct n'existe pas")),
                        List.of(Reference.of(defaultAgencyId, studyUnitId, "1", "StudyUnit")),
                        List.of(),
                        "insee:StatisticalOperationSeries",
                        List.of(Reference.of(defaultAgencyId, groupLogicalProductId, "1", "LogicalProduct")));
                logger.info(
                        "Creating the example group referencing a missing logical product: id={}, logicalProduct={}",
                        groupId,
                        groupLogicalProductId);
                groupService.createOrUpdate(group);
            } catch (Exception e) {
                logger.error(
                        "Failed to create the example group and study unit referencing missing logical products", e);
            }
        };
    }

    /**
     * Exemples de Groups dont le LogicalProduct existe mais n'expose pas tous les schemes attendus :
     * <ul>
     *   <li>« sans CategoryScheme » : un CodeListScheme seulement — ranger des catégories (donc une
     *       liste de codes avec ses libellés) y est refusé ({@code GROUP_MISSING_CATEGORY_SCHEME}) ;</li>
     *   <li>« sans ManagedRepresentationScheme » : CodeListScheme et CategoryScheme — ranger des
     *       valeurs sentinelles y est refusé ({@code GROUP_MISSING_MANAGED_REPRESENTATION_SCHEME}).</li>
     * </ul>
     * Le CodeListScheme est toujours présent : sans lui, l'erreur « liste de codes » passerait avant
     * celle que l'exemple veut reproduire. Chaque Group classe une StudyUnit complète
     * (LogicalProduct + VariableScheme) portant une PhysicalInstance, pour que seule l'erreur côté
     * Group se manifeste.
     * <p>
     * Indépendant de {@link #initColecticaGroups} : ids déterministes, donc l'init reste rejouable.
     */
    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    @ConditionalOnProperty(name = LARGE_CODE_LIST_ONLY_PROPERTY, havingValue = "false", matchIfMissing = true)
    CommandLineRunner initColecticaIncompleteGroupSchemesExample(
            GroupService groupService,
            StudyUnitService studyUnitService,
            DDIService ddiService,
            ColecticaConfiguration colecticaConfiguration) {
        return args -> {
            logger.info("=== Creating the example groups whose logical product lacks some schemes ===");
            createIncompleteGroupSchemesExample(
                    groupService,
                    studyUnitService,
                    ddiService,
                    colecticaConfiguration,
                    WITHOUT_CATEGORY_SCHEME_EXAMPLE_GROUP_SEED,
                    "EXEMPLE - groupe sans CategoryScheme ni ManagedRepresentationScheme",
                    false);
            createIncompleteGroupSchemesExample(
                    groupService,
                    studyUnitService,
                    ddiService,
                    colecticaConfiguration,
                    WITHOUT_MANAGED_REPRESENTATION_SCHEME_EXAMPLE_GROUP_SEED,
                    "EXEMPLE - groupe sans ManagedRepresentationScheme",
                    true);
        };
    }

    private void createIncompleteGroupSchemesExample(
            GroupService groupService,
            StudyUnitService studyUnitService,
            DDIService ddiService,
            ColecticaConfiguration colecticaConfiguration,
            String groupSeed,
            String groupLabel,
            boolean withCategoryScheme) {
        String defaultAgencyId = colecticaConfiguration.server().defaultAgencyId();
        String defaultLang = colecticaConfiguration.langs().getFirst();
        String versionResponsibility = colecticaConfiguration.server().versionResponsibility();
        String versionDate = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

        try {
            // Côté StudyUnit tout est complet : LogicalProduct + VariableScheme, puis la PI, puis la
            // StudyUnit qui les référence — dans cet ordre, pour que Colectica ne fabrique pas de stubs.
            String studyUnitSeed = groupSeed + EXAMPLE_STUDY_UNIT_SEED_SUFFIX;
            Reference studyUnitLogicalProductRef =
                    createStudyUnitLogicalProduct(ddiService, studyUnitSeed, groupLabel, defaultAgencyId, defaultLang);

            String physicalInstanceLabel = groupLabel + " - PI";
            Ddi4Response piResponse = ddiService.createPhysicalInstance(
                    new CreatePhysicalInstanceRequest(
                            physicalInstanceLabel, physicalInstanceLabel, null, null, null, null, null),
                    physicalInstanceIds(studyUnitSeed));
            Ddi4PhysicalInstance physicalInstance =
                    piResponse.physicalInstance().getFirst();

            String studyUnitId = generateDeterministicUuid(studyUnitSeed);
            Ddi4StudyUnit studyUnit = new Ddi4StudyUnit(
                    Ddi4StudyUnit.TYPE_NAME,
                    CogsDate.ofDateTime(versionDate),
                    "urn:ddi:%s:%s:1".formatted(defaultAgencyId, studyUnitId),
                    defaultAgencyId,
                    studyUnitId,
                    "1",
                    new Citation(LangStrings.of(defaultLang, groupLabel + " - study unit")),
                    null,
                    List.of(Reference.of(
                            physicalInstance.agency(),
                            physicalInstance.id(),
                            physicalInstance.version(),
                            "PhysicalInstance")),
                    List.of(studyUnitLogicalProductRef));
            logger.info("Creating the example study unit: id={}, group seed={}", studyUnitId, groupSeed);
            studyUnitService.createOrUpdate(studyUnit);

            // Côté Group : un CodeListScheme toujours, un CategoryScheme selon l'exemple, jamais de
            // ManagedRepresentationScheme.
            String codeListSchemeId = generateDeterministicUuid(groupSeed + CODE_LIST_SCHEME_SEED_SUFFIX);
            ddiService.createCodeListScheme(new Ddi4CodeListScheme(
                    Ddi4CodeListScheme.TYPE_NAME,
                    CogsDate.ofDateTime(versionDate),
                    "urn:ddi:%s:%s:1".formatted(defaultAgencyId, codeListSchemeId),
                    defaultAgencyId,
                    codeListSchemeId,
                    "1",
                    LangStrings.of(defaultLang, groupLabel + " Code List Scheme"),
                    List.of()));

            List<Reference> categorySchemeRefs = null;
            if (withCategoryScheme) {
                String categorySchemeId = generateDeterministicUuid(groupSeed + CATEGORY_SCHEME_SEED_SUFFIX);
                ddiService.createCategoryScheme(new Ddi4CategoryScheme(
                        Ddi4CategoryScheme.TYPE_NAME,
                        CogsDate.ofDateTime(versionDate),
                        "urn:ddi:%s:%s:1".formatted(defaultAgencyId, categorySchemeId),
                        defaultAgencyId,
                        categorySchemeId,
                        "1",
                        LangStrings.of(defaultLang, groupLabel + " Category Scheme"),
                        List.of()));
                categorySchemeRefs = List.of(Reference.of(defaultAgencyId, categorySchemeId, "1", "CategoryScheme"));
            }

            String logicalProductId = generateDeterministicUuid(groupSeed + LOGICAL_PRODUCT_SEED_SUFFIX);
            ddiService.createLogicalProduct(new Ddi4LogicalProduct(
                    Ddi4LogicalProduct.TYPE_NAME,
                    CogsDate.ofDateTime(versionDate),
                    "urn:ddi:%s:%s:1".formatted(defaultAgencyId, logicalProductId),
                    defaultAgencyId,
                    logicalProductId,
                    "1",
                    LangStrings.of(defaultLang, groupLabel + " Logical Product"),
                    List.of(Reference.of(defaultAgencyId, codeListSchemeId, "1", "CodeListScheme")),
                    categorySchemeRefs,
                    null));

            String groupId = generateDeterministicUuid(groupSeed);
            Ddi4Group group = new Ddi4Group(
                    Ddi4Group.TYPE_NAME,
                    CogsDate.ofDateTime(versionDate),
                    "urn:ddi:%s:%s:1".formatted(defaultAgencyId, groupId),
                    defaultAgencyId,
                    groupId,
                    "1",
                    versionResponsibility,
                    new Citation(LangStrings.of(defaultLang, groupLabel)),
                    List.of(Reference.of(defaultAgencyId, studyUnitId, "1", "StudyUnit")),
                    List.of(),
                    "insee:StatisticalOperationSeries",
                    List.of(Reference.of(defaultAgencyId, logicalProductId, "1", "LogicalProduct")));
            logger.info(
                    "Creating the example group: id={}, label='{}', logicalProduct={}",
                    groupId,
                    groupLabel,
                    logicalProductId);
            groupService.createOrUpdate(group);
        } catch (Exception e) {
            logger.error("Failed to create the example group '{}'", groupLabel, e);
        }
    }

    /** Graine des ids déterministes de l'exemple « variables rangées dans des VariableGroup » (#1387). */
    static final String VARIABLE_GROUP_EXAMPLE_SEED = "example:group:variable-groups";

    /**
     * Exemple reproduisant #1387 (EAR 2025 / BPE 2024 de la démo) : un Group → une StudyUnit →
     * LogicalProduct → VariableScheme qui ne référence <em>aucune</em> variable en direct, seulement
     * deux VariableGroup (LOGEMENT, INDIVIDU), LOGEMENT contenant lui-même un VariableGroup imbriqué
     * (CHAUFFAGE). Cinq variables en tout. La StudyUnit porte une PhysicalInstance vide : la liste
     * « réutiliser une variable » de cette PI doit proposer les cinq variables.
     * <p>
     * Le modèle DDI4 n'a pas de VariableGroup : les groupes et le scheme sont écrits en fragments
     * DDI 3.3, comme le CodeListGroup mutualisé. Ids déterministes, donc l'init reste rejouable.
     */
    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    @ConditionalOnProperty(name = LARGE_CODE_LIST_ONLY_PROPERTY, havingValue = "false", matchIfMissing = true)
    CommandLineRunner initColecticaVariableGroupExample(
            GroupService groupService,
            StudyUnitService studyUnitService,
            DDIService ddiService,
            ColecticaClient colecticaClient,
            DDI4toDDI3ConverterService ddi4ToDdi3Converter,
            ColecticaConfiguration colecticaConfiguration) {
        return args -> {
            logger.info("=== Creating the example study unit whose variables are filed in variable groups ===");
            try {
                createVariableGroupExample(
                        groupService,
                        studyUnitService,
                        ddiService,
                        colecticaClient,
                        ddi4ToDdi3Converter,
                        colecticaConfiguration);
            } catch (Exception e) {
                logger.error("Failed to create the example study unit whose variables are filed in variable groups", e);
            }
        };
    }

    /** Un VariableGroup de l'exemple : ses variables (nom → libellé) et ses sous-groupes. */
    private record ExampleVariableGroup(
            String code, String label, Map<String, String> variables, List<String> subGroups) {}

    /**
     * Les groupes de l'exemple, dans l'ordre d'enregistrement : le groupe imbriqué avant celui qui le
     * référence. Seuls LOGEMENT et INDIVIDU sont référencés par le VariableScheme.
     */
    private static final List<ExampleVariableGroup> EXAMPLE_VARIABLE_GROUPS = List.of(
            new ExampleVariableGroup(
                    "CHAUFFAGE",
                    "Chauffage du logement",
                    Map.of("CHAUFF_MODE", "Mode de chauffage principal"),
                    List.of()),
            new ExampleVariableGroup(
                    "LOGEMENT",
                    "Logement",
                    Map.of("NBPIECES", "Nombre de pièces du logement", "SURFACE", "Surface du logement"),
                    List.of("CHAUFFAGE")),
            new ExampleVariableGroup(
                    "INDIVIDU",
                    "Individu",
                    Map.of("AGE", "Âge de l'individu", "SEXE", "Sexe de l'individu"),
                    List.of()));

    private static final List<String> TOP_LEVEL_EXAMPLE_VARIABLE_GROUPS = List.of("LOGEMENT", "INDIVIDU");

    private void createVariableGroupExample(
            GroupService groupService,
            StudyUnitService studyUnitService,
            DDIService ddiService,
            ColecticaClient colecticaClient,
            DDI4toDDI3ConverterService ddi4ToDdi3Converter,
            ColecticaConfiguration colecticaConfiguration) {
        var server = colecticaConfiguration.server();
        String agency = server.defaultAgencyId();
        String lang = colecticaConfiguration.langs().getFirst();
        String versionDate = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        String label = "EXEMPLE - variables rangées dans des VariableGroup";
        String studyUnitSeed = VARIABLE_GROUP_EXAMPLE_SEED + EXAMPLE_STUDY_UNIT_SEED_SUFFIX;

        // 1. Les variables, avant les groupes qui les référencent (pas de stubs Colectica).
        List<Ddi4Variable> variables = new ArrayList<>();
        Map<String, List<Reference>> variableRefsByGroup = new HashMap<>();
        for (ExampleVariableGroup group : EXAMPLE_VARIABLE_GROUPS) {
            List<Reference> refs = new ArrayList<>();
            group.variables().entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .forEach(entry -> {
                        String variableId =
                                generateDeterministicUuid(VARIABLE_GROUP_EXAMPLE_SEED + "#variable-" + entry.getKey());
                        variables.add(new Ddi4Variable(
                                Ddi4Variable.TYPE_NAME,
                                CogsDate.ofDateTime(versionDate),
                                "urn:ddi:%s:%s:1".formatted(agency, variableId),
                                agency,
                                variableId,
                                "1",
                                null,
                                LangStrings.of(lang, entry.getKey()),
                                LangStrings.of(lang, entry.getValue()),
                                null,
                                null,
                                null));
                        refs.add(Reference.of(agency, variableId, "1", Ddi4Variable.TYPE_NAME));
                    });
            variableRefsByGroup.put(group.code(), refs);
        }
        Ddi3Response variableItems = ddi4ToDdi3Converter.convertDdi4ToDdi3(
                new Ddi4Response(Ddi4Response.SCHEMA_ID, null, null, null, variables, null, null, null));
        colecticaClient.createOrUpdateItems(new ColecticaCreateItemRequest(variableItems.items().stream()
                .map(ColecticaItems::toColecticaItem)
                .toList()));
        logger.info("Example variable groups: {} variables registered", variables.size());

        // 2. Les VariableGroup, le groupe imbriqué avant celui qui le référence.
        for (ExampleVariableGroup group : EXAMPLE_VARIABLE_GROUPS) {
            String groupId = exampleVariableGroupId(group.code());
            String xml = newVariableGroupFragment(
                    agency,
                    groupId,
                    lang,
                    versionDate,
                    group.label(),
                    variableRefsByGroup.get(group.code()),
                    group.subGroups().stream()
                            .map(code -> Reference.of(agency, exampleVariableGroupId(code), "1", "VariableGroup"))
                            .toList());
            colecticaClient.createOrUpdateItems(new ColecticaCreateItemRequest(List.of(rawItem(
                    server,
                    server.itemTypes().get(ColecticaItemTypes.VARIABLE_GROUP),
                    agency,
                    groupId,
                    xml,
                    versionDate))));
            logger.info("Example variable group {} registered: {}/{}", group.code(), agency, groupId);
        }

        // 3. Le VariableScheme, qui ne référence que les groupes de tête — aucune variable en direct.
        String variableSchemeId = generateDeterministicUuid(studyUnitSeed + VARIABLE_SCHEME_SEED_SUFFIX);
        String schemeXml = newVariableSchemeOfGroupsFragment(
                agency,
                variableSchemeId,
                lang,
                versionDate,
                label + " Variable Scheme",
                TOP_LEVEL_EXAMPLE_VARIABLE_GROUPS.stream()
                        .map(code -> Reference.of(agency, exampleVariableGroupId(code), "1", "VariableGroup"))
                        .toList());
        colecticaClient.createOrUpdateItems(new ColecticaCreateItemRequest(List.of(rawItem(
                server,
                server.itemTypes().get(ColecticaItemTypes.VARIABLE_SCHEME),
                agency,
                variableSchemeId,
                schemeXml,
                versionDate))));

        // 4. LogicalProduct → PhysicalInstance (vide) → StudyUnit → Group.
        String logicalProductId = generateDeterministicUuid(studyUnitSeed + STUDY_UNIT_LOGICAL_PRODUCT_SEED_SUFFIX);
        ddiService.createLogicalProduct(new Ddi4LogicalProduct(
                Ddi4LogicalProduct.TYPE_NAME,
                CogsDate.ofDateTime(versionDate),
                "urn:ddi:%s:%s:1".formatted(agency, logicalProductId),
                agency,
                logicalProductId,
                "1",
                LangStrings.of(lang, label + " Study Unit Logical Product"),
                null,
                null,
                List.of(Reference.of(agency, variableSchemeId, "1", "VariableScheme"))));

        String physicalInstanceLabel = label + " - PI";
        Ddi4PhysicalInstance physicalInstance = ddiService
                .createPhysicalInstance(
                        new CreatePhysicalInstanceRequest(
                                physicalInstanceLabel, physicalInstanceLabel, null, null, null, null, null),
                        physicalInstanceIds(studyUnitSeed))
                .physicalInstance()
                .getFirst();

        String studyUnitId = generateDeterministicUuid(studyUnitSeed);
        studyUnitService.createOrUpdate(new Ddi4StudyUnit(
                Ddi4StudyUnit.TYPE_NAME,
                CogsDate.ofDateTime(versionDate),
                "urn:ddi:%s:%s:1".formatted(agency, studyUnitId),
                agency,
                studyUnitId,
                "1",
                new Citation(LangStrings.of(lang, label + " - study unit")),
                null,
                List.of(Reference.of(
                        physicalInstance.agency(),
                        physicalInstance.id(),
                        physicalInstance.version(),
                        "PhysicalInstance")),
                List.of(Reference.of(agency, logicalProductId, "1", "LogicalProduct"))));

        String groupId = generateDeterministicUuid(VARIABLE_GROUP_EXAMPLE_SEED);
        groupService.createOrUpdate(new Ddi4Group(
                Ddi4Group.TYPE_NAME,
                CogsDate.ofDateTime(versionDate),
                "urn:ddi:%s:%s:1".formatted(agency, groupId),
                agency,
                groupId,
                "1",
                server.versionResponsibility(),
                new Citation(LangStrings.of(lang, label)),
                List.of(Reference.of(agency, studyUnitId, "1", "StudyUnit")),
                List.of(),
                "insee:StatisticalOperationSeries",
                null));
        logger.info(
                "Example study unit with variable groups created: studyUnit={}/{}, variableScheme={}, physicalInstance={}",
                agency,
                studyUnitId,
                variableSchemeId,
                physicalInstance.id());
    }

    private static String exampleVariableGroupId(String code) {
        return generateDeterministicUuid(VARIABLE_GROUP_EXAMPLE_SEED + "#variablegroup-" + code);
    }

    private static ColecticaItemResponse rawItem(
            ColecticaConfiguration.ColecticaInstanceConfiguration server,
            String itemType,
            String agency,
            String id,
            String xml,
            String versionDate) {
        return new ColecticaItemResponse(
                itemType,
                agency,
                1,
                id,
                xml,
                versionDate,
                server.versionResponsibility(),
                false,
                false,
                false,
                server.itemFormat());
    }

    /** Un VariableGroup (fragment DDI 3.3) : ses variables puis ses sous-groupes. */
    static String newVariableGroupFragment(
            String agency,
            String id,
            String lang,
            String versionDate,
            String label,
            List<Reference> variableReferences,
            List<Reference> subGroupReferences) {
        FragmentDocument doc = FragmentDocument.Factory.newInstance();
        VariableGroupType group = doc.addNewFragment().addNewVariableGroup();
        group.setIsUniversallyUnique(true);
        group.setVersionDate(versionDate);
        group.addNewURN().setStringValue("urn:ddi:%s:%s:1".formatted(agency, id));
        group.addAgency(agency);
        group.addNewID().setStringValue(id);
        group.addVersion("1");
        var name = group.addNewVariableGroupName().addNewString();
        name.setStringValue(label);
        name.setLang(lang);
        writeLabel(group.addNewLabel(), lang, label);
        for (Reference reference : variableReferences) {
            populateReference(group.addNewVariableReference(), reference, TypeOfObjectType.VARIABLE);
        }
        for (Reference reference : subGroupReferences) {
            populateReference(group.addNewVariableGroupReference(), reference, TypeOfObjectType.VARIABLE_GROUP);
        }
        return doc.xmlText(ddi33FragmentXmlOptions());
    }

    /** Un VariableScheme (fragment DDI 3.3) qui ne référence que des VariableGroup. */
    static String newVariableSchemeOfGroupsFragment(
            String agency, String id, String lang, String versionDate, String label, List<Reference> groupReferences) {
        FragmentDocument doc = FragmentDocument.Factory.newInstance();
        VariableSchemeType scheme = doc.addNewFragment().addNewVariableScheme();
        scheme.setIsUniversallyUnique(true);
        scheme.setVersionDate(versionDate);
        scheme.addNewURN().setStringValue("urn:ddi:%s:%s:1".formatted(agency, id));
        scheme.addAgency(agency);
        scheme.addNewID().setStringValue(id);
        scheme.addVersion("1");
        writeLabel(scheme.addNewLabel(), lang, label);
        for (Reference reference : groupReferences) {
            populateReference(scheme.addNewVariableGroupReference(), reference, TypeOfObjectType.VARIABLE_GROUP);
        }
        return doc.xmlText(ddi33FragmentXmlOptions());
    }

    private static void writeLabel(LabelType target, String lang, String value) {
        ContentType content = target.addNewContent();
        content.setLang(lang);
        try (XmlCursor cursor = content.newCursor()) {
            cursor.toEndToken();
            cursor.insertChars(value);
        }
    }

    private static void populateReference(ReferenceType target, Reference reference, TypeOfObjectType.Enum type) {
        target.addAgency(reference.agency());
        target.addNewID().setStringValue(reference.id());
        target.addVersion(reference.version());
        target.setTypeOfObject(type);
    }

    /** Graine des ids déterministes de la liste de codes mutualisée volumineuse (et de ses catégories). */
    static final String LARGE_MUTUALIZED_CODE_LIST_SEED = "example:codelist:mutualized-45000-codes";

    private static final int LARGE_MUTUALIZED_CODE_LIST_SIZE = 45_000;

    /** Nombre maximal d'items par appel {@code POST item} : 45 000 catégories d'un coup seraient refusées. */
    private static final int ITEM_BATCH_SIZE = 1_000;

    private static final String LARGE_CODE_LIST_CATEGORY_SEED_SUFFIX = "#category-";

    /**
     * Exemple de liste de codes mutualisée volumineuse — 45 000 codes, chacun avec sa catégorie —
     * pour reproduire les problèmes de performance du front (listing, ouverture, sélection).
     * <p>
     * La liste est rendue mutualisée en la référençant depuis le premier CodeListGroup de
     * {@code mutualized-codes-groups} : c'est lui que la stratégie {@code configured-groups} interroge.
     * S'il existe déjà, son contenu est conservé et la référence lui est ajoutée ; sinon il est créé.
     * Sans groupe configuré (stratégie {@code package-walk}), l'exemple n'est pas créé.
     * <p>
     * Ids déterministes : l'init reste rejouable. Comme l'envoi des 45 000 catégories est long, il est
     * sauté si la liste de codes existe déjà dans Colectica (elle est écrite en dernier).
     */
    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    CommandLineRunner initColecticaLargeMutualizedCodeListExample(
            ColecticaClient colecticaClient,
            DDI4toDDI3ConverterService ddi4ToDdi3Converter,
            ColecticaConfiguration colecticaConfiguration,
            MutualizedCodesProperties mutualizedCodesProperties) {
        return args -> {
            if (mutualizedCodesProperties.mutualizedCodesStrategy()
                            != MutualizedCodesProperties.Strategy.CONFIGURED_GROUPS
                    || mutualizedCodesProperties.mutualizedCodesGroups().isEmpty()) {
                logger.warn(
                        "No configured mutualized CodeListGroup: the large mutualized code list example is skipped");
                return;
            }
            logger.info(
                    "=== Creating the example mutualized code list with {} codes ===", LARGE_MUTUALIZED_CODE_LIST_SIZE);

            var server = colecticaConfiguration.server();
            String defaultAgencyId = server.defaultAgencyId();
            String defaultLang = colecticaConfiguration.langs().getFirst();
            MutualizedCodesProperties.GroupRef groupRef =
                    mutualizedCodesProperties.mutualizedCodesGroups().getFirst();
            String groupAgencyId =
                    groupRef.agencyId() == null || groupRef.agencyId().isBlank()
                            ? defaultAgencyId
                            : groupRef.agencyId();
            String codeListId = generateDeterministicUuid(LARGE_MUTUALIZED_CODE_LIST_SEED);

            try {
                if (findItem(colecticaClient, defaultAgencyId, codeListId) == null) {
                    createLargeCodeList(colecticaClient, ddi4ToDdi3Converter, codeListId, defaultAgencyId, defaultLang);
                } else {
                    logger.info("Example mutualized code list {}/{} already exists", defaultAgencyId, codeListId);
                }

                ColecticaItemResponse existingGroup = findItem(colecticaClient, groupAgencyId, groupRef.identifier());
                Reference codeListReference = Reference.of(defaultAgencyId, codeListId, "1", Ddi4CodeList.TYPE_NAME);
                String versionDate = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
                String groupXml = existingGroup == null
                        ? newCodeListGroupFragment(
                                groupAgencyId, groupRef.identifier(), defaultLang, versionDate, codeListReference)
                        : withCodeListReference(existingGroup.item(), codeListReference);
                logger.info(
                        "Filing the example code list in the mutualized CodeListGroup {}/{} ({})",
                        groupAgencyId,
                        groupRef.identifier(),
                        existingGroup == null ? "created" : "updated");
                colecticaClient.createOrUpdateItems(new ColecticaCreateItemRequest(List.of(new ColecticaItemResponse(
                        server.itemTypes().get("CodeListGroup"),
                        groupAgencyId,
                        existingGroup == null ? 1 : existingGroup.version(),
                        groupRef.identifier(),
                        groupXml,
                        versionDate,
                        server.versionResponsibility(),
                        false,
                        false,
                        false,
                        server.itemFormat()))));
            } catch (Exception e) {
                logger.error("Failed to create the example mutualized code list", e);
            }
        };
    }

    private void createLargeCodeList(
            ColecticaClient colecticaClient,
            DDI4toDDI3ConverterService ddi4ToDdi3Converter,
            String codeListId,
            String defaultAgencyId,
            String defaultLang) {
        String versionDate = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        List<Ddi3Response.Ddi3Item> categoryItems = new ArrayList<>();
        List<Code> codes = new ArrayList<>();
        for (int index = 1; index <= LARGE_MUTUALIZED_CODE_LIST_SIZE; index++) {
            String value = "%05d".formatted(index);
            String categoryId = generateDeterministicUuid(
                    LARGE_MUTUALIZED_CODE_LIST_SEED + LARGE_CODE_LIST_CATEGORY_SEED_SUFFIX + value);
            categoryItems.add(ddi4ToDdi3Converter.toCategoryItem(new Ddi4Category(
                    Ddi4Category.TYPE_NAME,
                    CogsDate.ofDateTime(versionDate),
                    "urn:ddi:%s:%s:1".formatted(defaultAgencyId, categoryId),
                    defaultAgencyId,
                    categoryId,
                    "1",
                    LangStrings.of(defaultLang, "Modalité " + value))));
            String codeId = generateDeterministicUuid(LARGE_MUTUALIZED_CODE_LIST_SEED + "#code-" + value);
            codes.add(new Code(
                    "urn:ddi:%s:%s:1".formatted(defaultAgencyId, codeId),
                    defaultAgencyId,
                    codeId,
                    "1",
                    Reference.of(defaultAgencyId, categoryId, "1", "Category"),
                    ValueType.of(value),
                    null));
        }

        // Les catégories avant la liste qui les référence, pour que Colectica n'en fabrique pas de stubs.
        for (int start = 0; start < categoryItems.size(); start += ITEM_BATCH_SIZE) {
            List<Ddi3Response.Ddi3Item> batch =
                    categoryItems.subList(start, Math.min(start + ITEM_BATCH_SIZE, categoryItems.size()));
            colecticaClient.createOrUpdateItems(new ColecticaCreateItemRequest(
                    batch.stream().map(ColecticaItems::toColecticaItem).toList()));
            logger.info("Example mutualized code list: {} categories registered", start + batch.size());
        }

        Ddi4CodeList codeList = new Ddi4CodeList(
                Ddi4CodeList.TYPE_NAME,
                CogsDate.ofDateTime(versionDate),
                "urn:ddi:%s:%s:1".formatted(defaultAgencyId, codeListId),
                defaultAgencyId,
                codeListId,
                "1",
                LangStrings.of(defaultLang, "EXEMPLE - liste mutualisée de 45 000 codes"),
                null,
                codes);
        Ddi3Response.Ddi3Item codeListItem = ddi4ToDdi3Converter.toCodeListItem(codeList);
        // Le convertisseur redéclare xmlns:r sur chaque élément : ~27 Mo pour 45 000 codes, que Colectica
        // refuse (400 « The input was not valid » au-delà de ~18 Mo). Namespace déclaré une seule fois et
        // codes sans URN : ~15 Mo, accepté.
        Ddi3Response.Ddi3Item compactCodeListItem = new Ddi3Response.Ddi3Item(
                codeListItem.itemType(),
                codeListItem.agencyId(),
                codeListItem.version(),
                codeListItem.identifier(),
                withoutCodeUrns(withReusableNamespaceDeclaredOnce(codeListItem.item())),
                codeListItem.versionDate(),
                codeListItem.versionResponsibility(),
                codeListItem.isPublished(),
                codeListItem.isDeprecated(),
                codeListItem.isProvisional(),
                codeListItem.itemFormat());
        colecticaClient.createOrUpdateItems(
                new ColecticaCreateItemRequest(List.of(ColecticaItems.toColecticaItem(compactCodeListItem))));
        logger.info(
                "Example mutualized code list {}/{} registered ({} characters)",
                defaultAgencyId,
                codeListId,
                compactCodeListItem.item().length());
    }

    /**
     * Le même fragment, le namespace {@code r} n'y étant déclaré qu'une fois, sur la racine
     * {@code <Fragment>}. xmlbeans ne sait pas l'y remonter seul (la racine n'utilise pas le préfixe).
     */
    static String withReusableNamespaceDeclaredOnce(String fragmentXml) {
        String declaration = "xmlns:r=\"ddi:reusable:3_3\"";
        return fragmentXml.replace(" " + declaration, "").replaceFirst("<Fragment ", "<Fragment " + declaration + " ");
    }

    /**
     * Le même fragment, sans {@code r:URN} ni {@code isUniversallyUnique} sur les codes : facultatifs
     * en DDI 3.3 (Agency/ID/Version identifient le code), ils pèsent ~80 octets par code. Avec eux,
     * 45 000 codes font ~19 Mo, que Colectica refuse (400 au-delà de ~18 Mo, mesuré sur la démo).
     */
    static String withoutCodeUrns(String fragmentXml) {
        return fragmentXml.replaceAll("<ddi:Code isUniversallyUnique=\"true\"><r:URN>[^<]*</r:URN>", "<ddi:Code>");
    }

    /** L'item, ou {@code null} s'il n'existe pas (Colectica répond 404, que le client lève en exception). */
    private static ColecticaItemResponse findItem(ColecticaClient colecticaClient, String agency, String id) {
        try {
            return colecticaClient.getItem(agency, id, null);
        } catch (RuntimeException _) {
            return null;
        }
    }

    /** Un CodeListGroup (fragment DDI 3.3) qui ne contient que {@code codeListReference}. */
    static String newCodeListGroupFragment(
            String agency, String id, String lang, String versionDate, Reference codeListReference) {
        FragmentDocument doc = FragmentDocument.Factory.newInstance();
        CodeListGroupType group = doc.addNewFragment().addNewCodeListGroup();
        group.setIsUniversallyUnique(true);
        group.setVersionDate(versionDate);
        group.addNewURN().setStringValue("urn:ddi:%s:%s:1".formatted(agency, id));
        group.addAgency(agency);
        group.addNewID().setStringValue(id);
        group.addVersion("1");
        var name = group.addNewCodeListGroupName().addNewString();
        name.setStringValue("Listes de codes mutualisées");
        name.setLang(lang);
        addCodeListReference(group, codeListReference);
        return doc.xmlText(ddi33FragmentXmlOptions());
    }

    /**
     * Le fragment CodeListGroup {@code groupXml} complété d'une référence vers
     * {@code codeListReference}, s'il ne la porte pas déjà. Le reste du fragment est repris tel quel :
     * le réenregistrer à l'identique ne doit rien effacer du groupe existant.
     */
    static String withCodeListReference(String groupXml, Reference codeListReference) throws XmlException {
        FragmentDocument doc = FragmentDocument.Factory.parse(groupXml);
        CodeListGroupType group = doc.getFragment().getCodeListGroup();
        boolean alreadyReferenced = Arrays.stream(group.getCodeListReferenceArray())
                .anyMatch(ref -> ref.getIDArray().length > 0
                        && codeListReference.id().equals(ref.getIDArray(0).getStringValue()));
        if (!alreadyReferenced) {
            addCodeListReference(group, codeListReference);
        }
        return doc.xmlText(ddi33FragmentXmlOptions());
    }

    private static void addCodeListReference(CodeListGroupType group, Reference codeListReference) {
        ReferenceType ref = group.addNewCodeListReference();
        ref.addAgency(codeListReference.agency());
        ref.addNewID().setStringValue(codeListReference.id());
        ref.addVersion(codeListReference.version());
        ref.setTypeOfObject(TypeOfObjectType.Enum.forString(Ddi4CodeList.TYPE_NAME));
    }

    private static XmlOptions ddi33FragmentXmlOptions() {
        Map<String, String> prefixes = new HashMap<>();
        prefixes.put("ddi:instance:3_3", "");
        prefixes.put("ddi:logicalproduct:3_3", "");
        prefixes.put("ddi:reusable:3_3", "r");
        XmlOptions options = new XmlOptions();
        options.setSaveSuggestedPrefixes(prefixes);
        return options;
    }

    private void verifyItemsInColectica(ColecticaClient colecticaClient, Map<String, String> itemTypes) {
        String groupItemType = itemTypes.get(ColecticaItemTypes.GROUP);
        String studyUnitItemType = itemTypes.get(ColecticaItemTypes.STUDY_UNIT);

        // Query Groups
        try {
            ColecticaResponse groupResponse = colecticaClient.query(List.of(groupItemType));
            logger.info(
                    "=== VERIFICATION: Groups total={} ===",
                    groupResponse != null ? groupResponse.totalResults() : "null");
            if (groupResponse != null && groupResponse.results() != null) {
                int count = 0;
                int withItem = 0;
                int withLabel = 0;
                for (var group : groupResponse.results()) {
                    if (group.item() != null) withItem++;
                    if (group.label() != null && !group.label().isEmpty()) withLabel++;
                    if (count < 3) {
                        logger.info(
                                "Group[{}]: id={}, label={}, versionDate={}, itemFormat={}, hasItem={}",
                                count,
                                group.identifier(),
                                group.label(),
                                group.versionDate(),
                                group.itemFormat(),
                                group.item() != null);
                    }
                    count++;
                }
                logger.info("=== Groups summary: total={}, withItem={}, withLabel={} ===", count, withItem, withLabel);
            }
        } catch (Exception e) {
            logger.error("Failed to verify groups", e);
        }

        // Query StudyUnits
        try {
            ColecticaResponse suResponse = colecticaClient.query(List.of(studyUnitItemType));
            logger.info(
                    "=== VERIFICATION: StudyUnits total={} ===",
                    suResponse != null ? suResponse.totalResults() : "null");
            if (suResponse != null && suResponse.results() != null) {
                int count = 0;
                int withItem = 0;
                int withLabel = 0;
                for (var su : suResponse.results()) {
                    if (su.item() != null) withItem++;
                    if (su.label() != null && !su.label().isEmpty()) withLabel++;
                    if (count < 3) {
                        logger.info(
                                "StudyUnit[{}]: id={}, label={}, versionDate={}, itemFormat={}, hasItem={}",
                                count,
                                su.identifier(),
                                su.label(),
                                su.versionDate(),
                                su.itemFormat(),
                                su.item() != null);
                    }
                    count++;
                }
                logger.info(
                        "=== StudyUnits summary: total={}, withItem={}, withLabel={} ===", count, withItem, withLabel);
            }
        } catch (Exception e) {
            logger.error("Failed to verify study units", e);
        }
    }

    /**
     * Crée, pour une StudyUnit, sa VariableScheme (initialement vide) puis le LogicalProduct qui la
     * classe, et renvoie la référence vers ce LogicalProduct (destinée à être classée par cette seule
     * StudyUnit). Le VariableScheme est créé avant le LogicalProduct qui le référence, lui-même avant
     * la StudyUnit, pour éviter que Colectica ne fabrique des stubs vides. Comme le LogicalProduct du
     * Group, il n'est classé que par un seul conteneur.
     */
    /** Ids déterministes de la PhysicalInstance d'une StudyUnit, dérivés du seed de cette StudyUnit. */
    private static PhysicalInstanceIds physicalInstanceIds(String studyUnitSeed) {
        return new PhysicalInstanceIds(
                generateDeterministicUuid(studyUnitSeed + PHYSICAL_INSTANCE_SEED_SUFFIX),
                generateDeterministicUuid(studyUnitSeed + DATA_RELATIONSHIP_SEED_SUFFIX),
                generateDeterministicUuid(studyUnitSeed + LOGICAL_RECORD_SEED_SUFFIX));
    }

    private Reference createStudyUnitLogicalProduct(
            DDIService ddiService,
            String studyUnitSeed,
            String labelPrefix,
            String defaultAgencyId,
            String defaultLang) {
        String versionDate = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);

        String variableSchemeId = generateDeterministicUuid(studyUnitSeed + VARIABLE_SCHEME_SEED_SUFFIX);
        Ddi4VariableScheme variableScheme = new Ddi4VariableScheme(
                Ddi4VariableScheme.TYPE_NAME,
                CogsDate.ofDateTime(versionDate),
                "urn:ddi:%s:%s:1".formatted(defaultAgencyId, variableSchemeId),
                defaultAgencyId,
                variableSchemeId,
                "1",
                LangStrings.of(defaultLang, labelPrefix + " Variable Scheme"),
                List.of());
        logger.info("Creating variable scheme: id={}, studyUnitSeed={}", variableSchemeId, studyUnitSeed);
        ddiService.createVariableScheme(variableScheme);

        String studyUnitLogicalProductId =
                generateDeterministicUuid(studyUnitSeed + STUDY_UNIT_LOGICAL_PRODUCT_SEED_SUFFIX);
        Ddi4LogicalProduct studyUnitLogicalProduct = new Ddi4LogicalProduct(
                Ddi4LogicalProduct.TYPE_NAME,
                CogsDate.ofDateTime(versionDate),
                "urn:ddi:%s:%s:1".formatted(defaultAgencyId, studyUnitLogicalProductId),
                defaultAgencyId,
                studyUnitLogicalProductId,
                "1",
                LangStrings.of(defaultLang, labelPrefix + " Study Unit Logical Product"),
                null,
                null,
                List.of(Reference.of(defaultAgencyId, variableSchemeId, "1", "VariableScheme")));
        logger.info(
                "Creating study unit logical product: id={}, studyUnitSeed={}, variableScheme={}",
                studyUnitLogicalProductId,
                studyUnitSeed,
                variableSchemeId);
        ddiService.createLogicalProduct(studyUnitLogicalProduct);

        return Reference.of(defaultAgencyId, studyUnitLogicalProductId, "1", "LogicalProduct");
    }

    /**
     * Références vers les items de l'exemple de valeurs sentinelles d'une variante de groupe, à
     * classer dans les schemes correspondants : la CodeList dans le CodeListScheme, les catégories
     * dans le CategoryScheme, la ManagedMissingValuesRepresentation dans le
     * ManagedRepresentationScheme.
     */
    private record SentinelValuesExample(
            Reference codeListReference,
            List<Reference> categoryReferences,
            Reference managedMissingValuesRepresentationReference) {}

    /**
     * Crée dans Colectica l'exemple de valeurs sentinelles d'une variante de groupe (cf. #1566) :
     * deux catégories (« Ne sait pas », « Refus »), la CodeList qui porte les codes NSP/REF, et la
     * ManagedMissingValuesRepresentation (type MissingCodeRepresentation) qui référence la CodeList.
     * Les ids sont déterministes (dérivés de la graine de la variante) pour que l'init soit rejouable.
     */
    private SentinelValuesExample createSentinelValuesExample(
            DDIService ddiService,
            String variantSeed,
            String groupLabel,
            String defaultAgencyId,
            String defaultLang,
            String versionDate) {
        record SentinelCode(String value, String categoryLabel) {}
        List<SentinelCode> sentinelCodes =
                List.of(new SentinelCode("NSP", "Ne sait pas"), new SentinelCode("REF", "Refus"));

        List<Reference> categoryReferences = new ArrayList<>();
        List<Code> codes = new ArrayList<>();
        for (SentinelCode sentinelCode : sentinelCodes) {
            String categoryId =
                    generateDeterministicUuid(variantSeed + SENTINEL_CATEGORY_SEED_SUFFIX + sentinelCode.value());
            Ddi4Category category = new Ddi4Category(
                    Ddi4Category.TYPE_NAME,
                    CogsDate.ofDateTime(versionDate),
                    "urn:ddi:%s:%s:1".formatted(defaultAgencyId, categoryId),
                    defaultAgencyId,
                    categoryId,
                    "1",
                    LangStrings.of(defaultLang, sentinelCode.categoryLabel()));
            logger.info("Creating sentinel category: id={}, label='{}'", categoryId, sentinelCode.categoryLabel());
            ddiService.createCategory(category);
            categoryReferences.add(Reference.of(defaultAgencyId, categoryId, "1", "Category"));

            String codeId = generateDeterministicUuid(variantSeed + SENTINEL_CODE_SEED_SUFFIX + sentinelCode.value());
            codes.add(new Code(
                    "urn:ddi:%s:%s:1".formatted(defaultAgencyId, codeId),
                    defaultAgencyId,
                    codeId,
                    "1",
                    Reference.of(defaultAgencyId, categoryId, "1", "Category"),
                    ValueType.of(sentinelCode.value()),
                    null));
        }

        String codeListId = generateDeterministicUuid(variantSeed + SENTINEL_CODE_LIST_SEED_SUFFIX);
        Ddi4CodeList codeList = new Ddi4CodeList(
                Ddi4CodeList.TYPE_NAME,
                CogsDate.ofDateTime(versionDate),
                "urn:ddi:%s:%s:1".formatted(defaultAgencyId, codeListId),
                defaultAgencyId,
                codeListId,
                "1",
                LangStrings.of(defaultLang, groupLabel + " Sentinel Values Code List"),
                null,
                codes);
        logger.info("Creating sentinel code list: id={}", codeListId);
        ddiService.createCodeList(codeList);

        String managedMissingValuesRepresentationId =
                generateDeterministicUuid(variantSeed + SENTINEL_MMVR_SEED_SUFFIX);
        Ddi4ManagedMissingValuesRepresentation managedMissingValuesRepresentation =
                new Ddi4ManagedMissingValuesRepresentation(
                        Ddi4ManagedMissingValuesRepresentation.TYPE_NAME,
                        CogsDate.ofDateTime(versionDate),
                        "urn:ddi:%s:%s:1".formatted(defaultAgencyId, managedMissingValuesRepresentationId),
                        defaultAgencyId,
                        managedMissingValuesRepresentationId,
                        "1",
                        LangStrings.of(defaultLang, groupLabel + " Sentinel Values"),
                        List.of(new CodeRepresentation(
                                Boolean.FALSE,
                                Reference.of(defaultAgencyId, codeListId, "1", Ddi4CodeList.TYPE_NAME))));
        logger.info(
                "Creating sentinel managed missing values representation: id={}", managedMissingValuesRepresentationId);
        ddiService.createManagedMissingValuesRepresentation(managedMissingValuesRepresentation);

        return new SentinelValuesExample(
                Reference.of(defaultAgencyId, codeListId, "1", Ddi4CodeList.TYPE_NAME),
                categoryReferences,
                Reference.of(
                        defaultAgencyId,
                        managedMissingValuesRepresentationId,
                        "1",
                        "ManagedMissingValuesRepresentation"));
    }

    /**
     * Crée une PhysicalInstance d'exemple contenant une unique variable « Code » dont la
     * {@code CodeListReference} pointe vers une liste de codes inexistante (id bidon). Sert à
     * reproduire le cas « variable associée à une liste de codes qui n'existe pas » : à l'ouverture
     * de la variable, le front affiche un message d'erreur explicite avec les agency/id de la
     * variable et de la liste de codes manquante.
     *
     * <p>La variable est rattachée au {@code LogicalRecord} de la PI (via {@code VariablesInRecord})
     * pour faire partie du set, et aucune {@code CodeList} n'est fournie dans la réponse : la
     * référence pointe donc volontairement dans le vide.
     */
    private void createMissingCodeListExample(DDIService ddiService, String defaultAgencyId, String defaultLang) {
        try {
            String label = "EXEMPLE - variable avec liste de codes inexistante";
            Ddi4Response created = ddiService.createPhysicalInstance(
                    new CreatePhysicalInstanceRequest(label, label, null, null, null, null, null),
                    physicalInstanceIds(MISSING_CODE_LIST_EXAMPLE_SEED));

            Ddi4PhysicalInstance pi = created.physicalInstance().getFirst();
            Ddi4DataRelationship dataRelationship = created.dataRelationship().getFirst();
            LogicalRecord logicalRecord = dataRelationship.logicalRecord().getFirst();

            String versionDate = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
            String variableId = generateDeterministicUuid("example:variable:missing-code-list");
            // Liste de codes qui n'existe pas : un UUID volontairement absent de Colectica.
            Reference missingCodeListRef =
                    Reference.of(defaultAgencyId, "00000000-0000-0000-0000-000000000000", "1", Ddi4CodeList.TYPE_NAME);

            Ddi4Variable variable = new Ddi4Variable(
                    Ddi4Variable.TYPE_NAME,
                    CogsDate.ofDateTime(versionDate),
                    "urn:ddi:%s:%s:1".formatted(defaultAgencyId, variableId),
                    defaultAgencyId,
                    variableId,
                    "1",
                    null,
                    LangStrings.of(defaultLang, "VAR_CL_FANTOME"),
                    LangStrings.of(defaultLang, "Variable référençant une liste de codes inexistante"),
                    null,
                    new VariableRepresentation(null, new CodeRepresentation(Boolean.FALSE, missingCodeListRef), null),
                    null);

            LogicalRecord updatedLogicalRecord = new LogicalRecord(
                    logicalRecord.urn(),
                    logicalRecord.agency(),
                    logicalRecord.id(),
                    logicalRecord.version(),
                    logicalRecord.label(),
                    new VariablesInRecord(List.of(Reference.of(defaultAgencyId, variableId, "1", "Variable"))));

            Ddi4DataRelationship updatedDataRelationship = new Ddi4DataRelationship(
                    Ddi4DataRelationship.TYPE_NAME,
                    dataRelationship.versionDate(),
                    dataRelationship.urn(),
                    dataRelationship.agency(),
                    dataRelationship.id(),
                    dataRelationship.version(),
                    dataRelationship.basedOnObject(),
                    dataRelationship.label(),
                    List.of(updatedLogicalRecord));

            Ddi4Response full = new Ddi4Response(
                    Ddi4Response.SCHEMA_ID,
                    created.topLevelReference(),
                    List.of(pi),
                    List.of(updatedDataRelationship),
                    List.of(variable),
                    null, // pas de CodeList : la référence de la variable pointe dans le vide
                    null,
                    null);

            ddiService.updateFullPhysicalInstance(pi.agency(), pi.id(), full);
            logger.info(
                    "Example PhysicalInstance with a missing code list created: {}/{} (variable {} -> code list {}/00000000-0000-0000-0000-000000000000)",
                    pi.agency(),
                    pi.id(),
                    variableId,
                    defaultAgencyId);
        } catch (Exception e) {
            logger.error("Failed to create the example PhysicalInstance with a missing code list", e);
        }
    }

    List<SeriesWithOperations> querySeriesAndOperations(
            RepositoryPublicationReader repositoryPublicationReader, String graphUri) throws RmesException {
        String sparql = FreeMarkerUtils.buildRequest(
                "operations/", "getSeriesWithOperations.ftlh", Map.of("GRAPH_URI", SparqlLiterals.iri(graphUri)));

        JSONArray results = repositoryPublicationReader.getResponseAsArray(sparql);

        // Group operations by series
        Map<String, SeriesBuilder> seriesMap = new HashMap<>();

        JSONUtils.stream(results).forEach(row -> {
            String seriesId = row.getString("seriesId");
            String seriesIri = row.getString("seriesIri");
            String seriesLabel = row.optString("seriesLabel", seriesId);

            SeriesBuilder builder =
                    seriesMap.computeIfAbsent(seriesId, k -> new SeriesBuilder(seriesId, seriesIri, seriesLabel));

            if (row.has("operationId") && !row.isNull("operationId")) {
                String operationId = row.getString("operationId");
                String operationIri = row.getString("operationIri");
                String operationLabel = row.optString("operationLabel", operationId);
                if (!operationId.isEmpty()) {
                    builder.addOperation(new OperationInfo(operationId, operationIri, operationLabel));
                }
            }
        });

        return seriesMap.values().stream().map(SeriesBuilder::build).toList();
    }

    record SeriesWithOperations(
            String seriesId, String seriesIri, String seriesLabel, List<OperationInfo> operations) {}

    record OperationInfo(String operationId, String operationIri, String operationLabel) {}

    record SeriesDdiAssociation(
            SeriesWithOperations series, String groupId, List<OperationDdiAssociation> operations) {}

    record OperationDdiAssociation(OperationInfo operation, String studyUnitId) {}

    /**
     * Associe chaque série à son Group DDI et chaque operation à sa StudyUnit DDI, via l'id
     * déterministe {@link AbstractColecticaItemRepository#generateDeterministicUuid(String)}
     * (le même que celui utilisé à la création). Méthode pure, sans effet de bord.
     */
    List<SeriesDdiAssociation> buildDdiAssociations(List<SeriesWithOperations> seriesData) {
        return seriesData.stream()
                .map(series -> new SeriesDdiAssociation(
                        series,
                        generateDeterministicUuid(series.seriesIri()),
                        series.operations().stream()
                                .map(op ->
                                        new OperationDdiAssociation(op, generateDeterministicUuid(op.operationIri())))
                                .toList()))
                .toList();
    }

    private void logDdiAssociations(List<SeriesDdiAssociation> associations, String defaultAgencyId) {
        logger.info("=== Series and operations associated with DDI objects: {} series ===", associations.size());
        for (SeriesDdiAssociation association : associations) {
            SeriesWithOperations series = association.series();
            logger.info(
                    "Series '{}' (id={}, iri={}) -> DDI Group {}:{} | {} operation(s)",
                    series.seriesLabel(),
                    series.seriesId(),
                    series.seriesIri(),
                    defaultAgencyId,
                    association.groupId(),
                    association.operations().size());
            for (OperationDdiAssociation op : association.operations()) {
                OperationInfo operation = op.operation();
                logger.info(
                        "    Operation '{}' (id={}, iri={}) -> DDI StudyUnit {}:{}",
                        operation.operationLabel(),
                        operation.operationId(),
                        operation.operationIri(),
                        defaultAgencyId,
                        op.studyUnitId());
            }
        }
    }

    private static class SeriesBuilder {
        private final String seriesId;
        private final String seriesIri;
        private final String seriesLabel;
        private final List<OperationInfo> operations = new ArrayList<>();

        SeriesBuilder(String seriesId, String seriesIri, String seriesLabel) {
            this.seriesId = seriesId;
            this.seriesIri = seriesIri;
            this.seriesLabel = seriesLabel;
        }

        void addOperation(OperationInfo op) {
            operations.add(op);
        }

        SeriesWithOperations build() {
            return new SeriesWithOperations(seriesId, seriesIri, seriesLabel, List.copyOf(operations));
        }
    }
}
