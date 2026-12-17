package fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside;

import fr.insee.rmes.modules.commons.hexagonal.ClientSidePort;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CategoryCodeListUsage;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CodeListVariableUsage;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CreatePhysicalInstanceRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Category;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CategoryScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CodeList;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CodeListScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4GroupResponse;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4LogicalProduct;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4ManagedMissingValuesRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4ManagedRepresentationScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnitResponse;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4VariableScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.DuplicatePhysicalInstanceRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.MutualizedCodeListCodes;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.OperationStudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialCodeListScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialCodesList;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialGroup;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialLogicalProduct;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialMissingValuesRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PartialPhysicalInstance;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceIds;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceParents;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.PhysicalInstanceSearchRow;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.ReuseVariablesRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.RolloverRequest;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.UpdatePhysicalInstanceRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;

@ClientSidePort
public interface DDIService {
    List<PartialPhysicalInstance> getPhysicalInstances();

    List<PartialPhysicalInstance> getPhysicalInstancesFilteredByStamp(Set<String> userStamps);

    List<PhysicalInstanceSearchRow> searchPhysicalInstances();

    List<PhysicalInstanceSearchRow> searchPhysicalInstancesFilteredByStamp(Set<String> userStamps);

    List<PartialLogicalProduct> getLogicalProducts();

    List<PartialGroup> getGroups();

    List<PartialGroup> getGroupsFilteredByStamp(Set<String> userStamps);

    Ddi4Response getDdi4PhysicalInstance(String agencyId, String id);

    List<Ddi4CodeList> getPhysicalInstanceCodeLists(String agencyId, String id);

    Ddi4GroupResponse getDdi4Group(String agencyId, String id);

    Ddi4Response updatePhysicalInstance(String agencyId, String id, UpdatePhysicalInstanceRequest request);

    /**
     * Remplace le contenu de la PhysicalInstance. Rien n'est relu après l'écriture : sur une grosse
     * instance, relire le set Colectica coûte des dizaines de secondes.
     */
    void updateFullPhysicalInstance(String agencyId, String id, Ddi4Response ddi4Response);

    /** Duplique la PhysicalInstance {@code agencyId/id} sous l'Étude de la requête et renvoie la copie. */
    Ddi4Response duplicatePhysicalInstance(String agencyId, String id, DuplicatePhysicalInstanceRequest request);

    /**
     * Crée une PhysicalInstance dans l'Étude de {@code agencyId/id} qui réutilise, sans les copier,
     * les variables choisies de la source (#1674), et la renvoie.
     */
    Ddi4Response reuseVariables(String agencyId, String id, ReuseVariablesRequest request);

    /**
     * Nouvelle période (#1672) : crée une PhysicalInstance dans une autre étude du groupe de
     * {@code agencyId/id}, qui copie les variables choisies (avec {@code BasedOn}) ou réutilise celles
     * déjà dérivées de la source dans l'étude cible, et la renvoie.
     */
    Ddi4Response rollover(String agencyId, String id, RolloverRequest request);

    Ddi4Response createPhysicalInstance(CreatePhysicalInstanceRequest request);

    /** Même création, mais avec les identifiants imposés par l'appelant (init local idempotent). */
    Ddi4Response createPhysicalInstance(CreatePhysicalInstanceRequest request, PhysicalInstanceIds ids);

    /**
     * Dernière version de l'item, ou {@link Optional#empty()} si le dépôt DDI ne le connaît pas : ce
     * que le miroir des opérations relit avant d'en réécrire le libellé (#1152).
     */
    Optional<Ddi4LogicalProduct> findLogicalProduct(String agencyId, String id);

    Optional<Ddi4CodeListScheme> findCodeListScheme(String agencyId, String id);

    Optional<Ddi4CategoryScheme> findCategoryScheme(String agencyId, String id);

    Optional<Ddi4ManagedRepresentationScheme> findManagedRepresentationScheme(String agencyId, String id);

    Optional<Ddi4VariableScheme> findVariableScheme(String agencyId, String id);

    void createLogicalProduct(Ddi4LogicalProduct logicalProduct);

    void createCodeListScheme(Ddi4CodeListScheme codeListScheme);

    void createCategoryScheme(Ddi4CategoryScheme categoryScheme);

    void createVariableScheme(Ddi4VariableScheme variableScheme);

    void createManagedRepresentationScheme(Ddi4ManagedRepresentationScheme managedRepresentationScheme);

    void createManagedMissingValuesRepresentation(
            Ddi4ManagedMissingValuesRepresentation managedMissingValuesRepresentation);

    void createCodeList(Ddi4CodeList codeList);

    void createCategory(Ddi4Category category);

    List<PartialCodesList> getMutualizedCodesLists();

    void evictMutualizedCodesListsCache();

    void evictPhysicalInstanceSearchRowsCache();

    /** Vide toutes les régions de cache Colectica (action d'administration). */
    void evictAllCaches();

    Ddi4Response getMutualizedCodesList(String agencyId, String id);

    /** Valeur et libellé de chaque code d'une liste mutualisée ; {@code null} si elle ne l'est pas. */
    MutualizedCodeListCodes getMutualizedCodeListCodes(String agencyId, String id);

    Ddi4Response getCodeList(String agencyId, String id, String version);

    String getCodeListXml(String agencyId, String id, String version);

    Ddi4Response getDataRelationships(String agencyId, String id, String version);

    String getDataRelationshipsXml(String agencyId, String id, String version);

    List<PartialLogicalProduct> getLogicalProductsByGroup(String agencyId, String groupId);

    List<PartialCodeListScheme> getCodeListSchemes();

    List<PartialCodeListScheme> getCodeListSchemesByLogicalProduct(String agencyId, String logicalProductId);

    List<PartialCodesList> getCodeListsByCodeListScheme(String agencyId, String codeListSchemeId);

    List<PartialCodesList> getCodeListsByGroup(String agencyId, String groupId);
    /**
     * Les CodeLists de valeurs sentinelles du groupe (cf. #1566) : celles référencées par une
     * {@code ManagedMissingValuesRepresentation} d'un {@code ManagedRepresentationScheme} du groupe.
     */
    List<PartialCodesList> getMissingCodesListsByGroup(String agencyId, String groupId);
    /**
     * Les ManagedMissingValuesRepresentations réutilisables du groupe (cf. #1566), avec libellé et
     * aperçu des codes de leur CodeList de sentinelles — alimente le sélecteur de réutilisation.
     */
    List<PartialMissingValuesRepresentation> getMissingValuesRepresentationsByGroup(String agencyId, String groupId);

    List<CodeListVariableUsage> getVariablesUsingCodeList(String codeListAgencyId, String codeListId);
    /**
     * Les CodeLists dont au moins un code référence la catégorie donnée — alimente la popup de
     * confirmation « catégorie partagée » côté front.
     */
    List<CategoryCodeListUsage> getCodeListsUsingCategory(String categoryAgencyId, String categoryId);
    /**
     * Les variables qui référencent la ManagedMissingValuesRepresentation donnée (cf. #1566) —
     * alimente la règle lecture seule/écriture des valeurs sentinelles côté front.
     */
    List<CodeListVariableUsage> getVariablesUsingMissingValuesRepresentation(String agencyId, String mmvrId);

    /**
     * Les variables du VariableScheme de la StudyUnit, réutilisables par ses PhysicalInstances
     * (#1387).
     */
    Ddi4Response getStudyUnitVariables(String agencyId, String studyUnitId);

    /**
     * Les variables utilisées par chaque PhysicalInstance de la StudyUnit : une variable présente
     * dans plusieurs fichiers est partagée (#1387).
     */
    List<CodeListVariableUsage> getStudyUnitVariableUsages(String agencyId, String studyUnitId);

    String getItemXml(String agency, String id, String version);

    String getItemXml(String agency, String id);

    PhysicalInstanceParents getPhysicalInstanceParents(String agencyId, String id);

    Optional<String> getStudyUnitXmlByOperationIri(String operationIri, @Nullable LocalDate modifiedSince);

    /**
     * La StudyUnit d'une opération et les PhysicalInstances qu'elle référence, en DDI 4 (#1145) —
     * pendant JSON de {@link #getStudyUnitXmlByOperationIri(String, LocalDate)}.
     */
    Optional<Ddi4StudyUnitResponse> getStudyUnitByOperationIri(String operationIri, @Nullable LocalDate modifiedSince);

    /**
     * Les PhysicalInstances de toutes les StudyUnits miroirs de l'opération d'identifiant
     * {@code operationId}, quelle que soit l'IRI sous laquelle elles la désignent ; vide sans miroir.
     */
    List<PartialPhysicalInstance> getPhysicalInstancesByOperation(String operationId);

    /**
     * Les StudyUnits miroirs de l'opération d'identifiant {@code operationId}, chacune avec le Group
     * qui la classe : là où créer un fichier de données de l'opération. Vide sans miroir.
     */
    List<OperationStudyUnit> getStudyUnitsByOperation(String operationId);
}
