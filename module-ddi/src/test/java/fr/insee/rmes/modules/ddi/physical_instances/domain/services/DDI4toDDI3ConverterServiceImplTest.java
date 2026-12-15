package fr.insee.rmes.modules.ddi.physical_instances.domain.services;

import static fr.insee.rmes.modules.ddi.physical_instances.domain.services.Lifecycle33TestFixtures.sentinelValuesMmvr;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.fasterxml.jackson.databind.ObjectMapper;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Citation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Code;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CodeRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CodeValue;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CogsDate;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi3Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Category;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CategoryGroup;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CategoryScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CodeList;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CodeListGroup;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4CodeListScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4DataRelationship;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Group;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4LogicalProduct;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4ManagedMissingValuesRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4ManagedRepresentationScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4PhysicalInstance;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4ResourcePackage;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Variable;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4VariableScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangStrings;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LogicalRecord;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.ValueType;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.VariableRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.VariablesInRecord;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DDI4toDDI3ConverterServiceImplTest {

    private DDI4toDDI3ConverterServiceImpl converter;

    private static final String VERSION_RESPONSIBILITY = "abcde";

    private static final Map<String, String> ITEM_TYPES = Map.ofEntries(
            Map.entry("PhysicalInstance", "a51e85bb-6259-4488-8df2-f08cb43485f8"),
            Map.entry("DataRelationship", "f39ff278-8500-45fe-a850-3906da2d242b"),
            Map.entry("Variable", "683889c6-f74b-4d5e-92ed-908c0a42bb2d"),
            Map.entry("CodeList", "8b108ef8-b642-4484-9c49-f88e4bf7cf1d"),
            Map.entry("CodeListScheme", "c5084949-3e3a-4b7f-9f5b-1a2b3c4d5e6f"),
            Map.entry("CategoryScheme", "1c11de94-a36d-4d80-95dc-950c6f37f624"),
            Map.entry("VariableScheme", "50907716-b67a-4dcd-8f9f-8a283cb5fee0"),
            Map.entry("LogicalProduct", "965c8d28-7d48-4950-bea7-04b27e52bb9b"),
            Map.entry("Category", "7e47c269-bcab-40f7-a778-af7bbc4e3d00"),
            Map.entry("ManagedRepresentationScheme", "16d4d829-41e1-4677-aa17-81190b6a0e66"),
            Map.entry("ManagedMissingValuesRepresentation", "c29c3125-2a53-4179-8fa6-aa3beb2bb5ed"),
            Map.entry("ResourcePackage", "679a61f5-4246-4c89-b482-924dec09af98"),
            Map.entry("CodeListGroup", "394b9ff3-7248-4ede-b945-9bebdbf56bed"),
            Map.entry("CategoryGroup", "8a3ba89d-70da-4ba1-871a-b41954175453"));

    @BeforeEach
    void setUp() {
        converter = new DDI4toDDI3ConverterServiceImpl(ITEM_TYPES, VERSION_RESPONSIBILITY);
    }

    @Test
    void shouldWriteConfiguredVersionResponsibilityInTheDdi3Fragment() {
        Ddi4PhysicalInstance pi = new Ddi4PhysicalInstance(
                Ddi4PhysicalInstance.TYPE_NAME,
                CogsDate.ofDateTime("2026-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:PhysicalInstance.saphir-rp99-sas:1",
                "fr.insee",
                "saphir-rp99-sas",
                "1",
                null,
                new Citation(LangStrings.of("fr-FR", "SAPHIR")),
                null);
        Ddi4Response ddi4 = new Ddi4Response("file:/jsonSchema.json", null, List.of(pi), null, null, null, null, null);

        Ddi3Response result = converter.convertDdi4ToDdi3(ddi4);

        // XmlBeans déclare le préfixe sur l'élément lui-même selon le fragment : le motif l'ignore.
        assertThat(result.items().get(0).item())
                .containsPattern(
                        "<r:VersionResponsibility[^>]*>" + VERSION_RESPONSIBILITY + "</r:VersionResponsibility>");
    }

    @Test
    void shouldConvertPhysicalInstance() {
        Ddi4PhysicalInstance pi = new Ddi4PhysicalInstance(
                Ddi4PhysicalInstance.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:PhysicalInstance.saphir-rp99-sas:1",
                "fr.insee",
                "saphir-rp99-sas",
                "1",
                null,
                new Citation(LangStrings.of("fr-FR", "SAPHIR")),
                List.of(Reference.of("fr.insee", "saphir-rp99-sas", "1", "DataRelationship")));
        Ddi4Response ddi4 = new Ddi4Response("file:/jsonSchema.json", null, List.of(pi), null, null, null, null, null);

        Ddi3Response.Ddi3Item item = convertSingleItem(ddi4);
        assertThat(item.itemType()).isEqualTo("a51e85bb-6259-4488-8df2-f08cb43485f8");
        assertThat(item.agencyId()).isEqualTo("fr.insee");
        assertThat(item.identifier()).isEqualTo("saphir-rp99-sas");
        assertThat(item.item()).contains("<ddi:PhysicalInstance").contains(">SAPHIR<");
    }

    @Test
    void shouldConvertDataRelationship() {
        Ddi4DataRelationship dr = new Ddi4DataRelationship(
                Ddi4DataRelationship.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:DataRelationship.saphir-rp99-sas:1",
                "fr.insee",
                "saphir-rp99-sas",
                "1",
                null,
                LangStrings.of("fr-FR", "SAPHIR - RP99"),
                List.of(new LogicalRecord(
                        LogicalRecord.TYPE_NAME,
                        "urn:ddi:fr.insee:lr:1",
                        "fr.insee",
                        "saphir-rp99-sas",
                        "1",
                        LangStrings.of("fr-FR", "SAPHIR - RP99"),
                        new VariablesInRecord(List.of()))));
        Ddi4Response ddi4 = new Ddi4Response("file:/jsonSchema.json", null, null, List.of(dr), null, null, null, null);

        Ddi3Response.Ddi3Item item = convertSingleItem(ddi4);
        assertThat(item.itemType()).isEqualTo("f39ff278-8500-45fe-a850-3906da2d242b");
        assertThat(item.item()).contains("<ddi:DataRelationship").contains(">SAPHIR - RP99<");
    }

    @Test
    void shouldConvertVariable() {
        Ddi4Variable var = new Ddi4Variable(
                Ddi4Variable.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:Variable.AGEMEN8:1",
                "fr.insee",
                "AGEMEN8",
                "1",
                null,
                LangStrings.of("fr-FR", "AGEMEN8"),
                LangStrings.of("fr-FR", "Âge détaillé"),
                null,
                new VariableRepresentation(
                        null,
                        new CodeRepresentation(
                                CodeRepresentation.TYPE_NAME,
                                false,
                                Reference.of("fr.insee", "CL_AGEMEN8", "1", "CodeList")),
                        null,
                        null,
                        null,
                        null),
                null);
        Ddi4Response ddi4 = new Ddi4Response("file:/jsonSchema.json", null, null, null, List.of(var), null, null, null);

        Ddi3Response.Ddi3Item item = convertSingleItem(ddi4);
        assertThat(item.itemType()).isEqualTo("683889c6-f74b-4d5e-92ed-908c0a42bb2d");
        assertThat(item.item())
                .contains("<ddi:Variable")
                .contains(">AGEMEN8<")
                .contains(">Âge détaillé<")
                .contains(">CL_AGEMEN8<");
    }

    @Test
    void shouldConvertCodeList() {
        Ddi4CodeList cl = new Ddi4CodeList(
                Ddi4CodeList.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:CodeList.CL_AGEMEN8:1",
                "fr.insee",
                "CL_AGEMEN8",
                "1",
                LangStrings.of("fr-FR", "Liste codes"),
                null,
                List.of());
        Ddi4Response ddi4 = new Ddi4Response("file:/jsonSchema.json", null, null, null, null, List.of(cl), null, null);

        Ddi3Response.Ddi3Item item = convertSingleItem(ddi4);
        assertThat(item.itemType()).isEqualTo("8b108ef8-b642-4484-9c49-f88e4bf7cf1d");
        assertThat(item.item()).contains("<ddi:CodeList").contains(">Liste codes<");
    }

    @Test
    void shouldConvertCategory() {
        Ddi4Category cat = new Ddi4Category(
                Ddi4Category.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:Category.CAT_0:1",
                "fr.insee",
                "CAT_0",
                "1",
                LangStrings.of("fr-FR", "0 an"));
        Ddi4Response ddi4 = new Ddi4Response("file:/jsonSchema.json", null, null, null, null, null, List.of(cat), null);

        Ddi3Response.Ddi3Item item = convertSingleItem(ddi4);
        assertThat(item.itemType()).isEqualTo("7e47c269-bcab-40f7-a778-af7bbc4e3d00");
        assertThat(item.item()).contains("<ddi:Category").contains(">0 an<");
    }

    /**
     * Valeurs sentinelles (#1566) : les MMVR du payload sont converties en items DDI 3 au save,
     * comme les autres types.
     */
    @Test
    void shouldConvertManagedMissingValuesRepresentations() {
        Ddi4ManagedMissingValuesRepresentation mmvr =
                sentinelValuesMmvr(CogsDate.ofDateTime("2025-01-21T13:48:46.363"));
        Ddi4Response ddi4 =
                new Ddi4Response("file:/jsonSchema.json", null, null, null, null, null, null, List.of(mmvr));

        Ddi3Response.Ddi3Item item = convertSingleItem(ddi4);
        assertThat(item.itemType()).isEqualTo("c29c3125-2a53-4179-8fa6-aa3beb2bb5ed");
        assertThat(item.item())
                .contains("<r:ManagedMissingValuesRepresentation")
                .contains(">Valeurs sentinelles NSP/REF<")
                .contains(">cl-sentinelles<");
    }

    @Test
    void shouldConvertCodeListSchemeToDdi3Item() {
        Ddi4CodeListScheme scheme = new Ddi4CodeListScheme(
                Ddi4CodeListScheme.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:CLS_1:1",
                "fr.insee",
                "CLS_1",
                "1",
                LangStrings.of("fr-FR", "Schéma listes"),
                List.of(Reference.of("fr.insee", "CL_AGEMEN8", "1", "CodeList")));

        Ddi3Response.Ddi3Item item = converter.toCodeListSchemeItem(scheme);

        assertThat(item.itemType()).isEqualTo("c5084949-3e3a-4b7f-9f5b-1a2b3c4d5e6f");
        assertThat(item.agencyId()).isEqualTo("fr.insee");
        assertThat(item.identifier()).isEqualTo("CLS_1");
        assertThat(item.version()).isEqualTo("1");
        assertThat(item.item())
                .contains("<ddi:CodeListScheme")
                .contains(">Schéma listes<")
                .contains(">CL_AGEMEN8<");
    }

    @Test
    void shouldConvertCategorySchemeToDdi3Item() {
        Ddi4CategoryScheme scheme = new Ddi4CategoryScheme(
                Ddi4CategoryScheme.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:CATS_1:1",
                "fr.insee",
                "CATS_1",
                "1",
                LangStrings.of("fr-FR", "Schéma catégories"),
                List.of(Reference.of("fr.insee", "CAT_1", "1", "Category")));

        Ddi3Response.Ddi3Item item = converter.toCategorySchemeItem(scheme);

        assertThat(item.itemType()).isEqualTo("1c11de94-a36d-4d80-95dc-950c6f37f624");
        assertThat(item.agencyId()).isEqualTo("fr.insee");
        assertThat(item.identifier()).isEqualTo("CATS_1");
        assertThat(item.version()).isEqualTo("1");
        assertThat(item.item())
                .contains("<ddi:CategoryScheme")
                .contains(">Schéma catégories<")
                .contains(">CAT_1<");
    }

    @Test
    void shouldConvertManagedRepresentationSchemeToDdi3Item() {
        Ddi4ManagedRepresentationScheme scheme = new Ddi4ManagedRepresentationScheme(
                Ddi4ManagedRepresentationScheme.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:MRS_1:1",
                "fr.insee",
                "MRS_1",
                "1",
                LangStrings.of("fr-FR", "Schéma représentations gérées"),
                List.of());

        Ddi3Response.Ddi3Item item = converter.toManagedRepresentationSchemeItem(scheme);

        assertThat(item.itemType()).isEqualTo("16d4d829-41e1-4677-aa17-81190b6a0e66");
        assertThat(item.agencyId()).isEqualTo("fr.insee");
        assertThat(item.identifier()).isEqualTo("MRS_1");
        assertThat(item.version()).isEqualTo("1");
        assertThat(item.item()).contains("<r:ManagedRepresentationScheme").contains(">Schéma représentations gérées<");
    }

    @Test
    void shouldConvertManagedMissingValuesRepresentationToDdi3Item() {
        Ddi4ManagedMissingValuesRepresentation mmvr = new Ddi4ManagedMissingValuesRepresentation(
                Ddi4ManagedMissingValuesRepresentation.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:MMVR_1:1",
                "fr.insee",
                "MMVR_1",
                "1",
                LangStrings.of("fr-FR", "Valeurs manquantes standard"),
                List.of(new CodeRepresentation(
                        CodeRepresentation.TYPE_NAME,
                        Boolean.FALSE,
                        Reference.of("fr.insee", "CL_SENTINEL", "1", "CodeList"))));

        Ddi3Response.Ddi3Item item = converter.toManagedMissingValuesRepresentationItem(mmvr);

        assertThat(item.itemType()).isEqualTo("c29c3125-2a53-4179-8fa6-aa3beb2bb5ed");
        assertThat(item.agencyId()).isEqualTo("fr.insee");
        assertThat(item.identifier()).isEqualTo("MMVR_1");
        assertThat(item.version()).isEqualTo("1");
        assertThat(item.item())
                .contains("<r:ManagedMissingValuesRepresentation")
                .contains(">Valeurs manquantes standard<")
                .contains(">CL_SENTINEL<");
    }

    @Test
    void shouldConvertCodeListToDdi3Item() {
        Ddi4CodeList codeList = new Ddi4CodeList(
                Ddi4CodeList.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:CL_1:1",
                "fr.insee",
                "CL_1",
                "1",
                LangStrings.of("fr-FR", "Liste sentinelle"),
                null,
                List.of(new Code(
                        Code.TYPE_NAME,
                        "urn:ddi:fr.insee:CODE_1:1",
                        "fr.insee",
                        "CODE_1",
                        "1",
                        Reference.of("fr.insee", "CAT_1", "1", "Category"),
                        ValueType.of("NSP"),
                        null)));

        Ddi3Response.Ddi3Item item = converter.toCodeListItem(codeList);

        assertThat(item.itemType()).isEqualTo("8b108ef8-b642-4484-9c49-f88e4bf7cf1d");
        assertThat(item.agencyId()).isEqualTo("fr.insee");
        assertThat(item.identifier()).isEqualTo("CL_1");
        assertThat(item.version()).isEqualTo("1");
        assertThat(item.item())
                .contains("CodeList")
                .contains(">Liste sentinelle<")
                .contains(">NSP<")
                .contains(">CAT_1<");
    }

    @Test
    void shouldConvertCategoryToDdi3Item() {
        Ddi4Category category = new Ddi4Category(
                Ddi4Category.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:CAT_1:1",
                "fr.insee",
                "CAT_1",
                "1",
                LangStrings.of("fr-FR", "Ne sait pas"));

        Ddi3Response.Ddi3Item item = converter.toCategoryItem(category);

        assertThat(item.itemType()).isEqualTo("7e47c269-bcab-40f7-a778-af7bbc4e3d00");
        assertThat(item.agencyId()).isEqualTo("fr.insee");
        assertThat(item.identifier()).isEqualTo("CAT_1");
        assertThat(item.version()).isEqualTo("1");
        assertThat(item.item()).contains("Category").contains(">Ne sait pas<");
    }

    @Test
    void shouldConvertVariableSchemeToDdi3Item() {
        Ddi4VariableScheme scheme = new Ddi4VariableScheme(
                Ddi4VariableScheme.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:VARS_1:1",
                "fr.insee",
                "VARS_1",
                "1",
                LangStrings.of("fr-FR", "Schéma variables"),
                List.of(Reference.of("fr.insee", "VAR_1", "1", "Variable")));

        Ddi3Response.Ddi3Item item = converter.toVariableSchemeItem(scheme);

        assertThat(item.itemType()).isEqualTo("50907716-b67a-4dcd-8f9f-8a283cb5fee0");
        assertThat(item.agencyId()).isEqualTo("fr.insee");
        assertThat(item.identifier()).isEqualTo("VARS_1");
        assertThat(item.version()).isEqualTo("1");
        assertThat(item.item())
                .contains("<ddi:VariableScheme")
                .contains(">Schéma variables<")
                .contains(">VAR_1<");
    }

    @Test
    void shouldConvertLogicalProductToDdi3Item() {
        Ddi4LogicalProduct logicalProduct = new Ddi4LogicalProduct(
                Ddi4LogicalProduct.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:LP_1:1",
                "fr.insee",
                "LP_1",
                "1",
                LangStrings.of("fr-FR", "Produit logique"),
                List.of(Reference.of("fr.insee", "CLS_1", "1", "CodeListScheme")));

        Ddi3Response.Ddi3Item item = converter.toLogicalProductItem(logicalProduct);

        assertThat(item.itemType()).isEqualTo("965c8d28-7d48-4950-bea7-04b27e52bb9b");
        assertThat(item.agencyId()).isEqualTo("fr.insee");
        assertThat(item.identifier()).isEqualTo("LP_1");
        assertThat(item.version()).isEqualTo("1");
        assertThat(item.item())
                .contains("<ddi:LogicalProduct")
                .contains(">Produit logique<")
                .contains(">CLS_1<");
    }

    @Test
    void shouldConvertGroupToDdi3ItemWithLogicalProductReference() {
        Ddi4Group group = new Ddi4Group(
                Ddi4Group.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:GROUP_1:1",
                "fr.insee",
                "GROUP_1",
                "1",
                "resp",
                new Citation(LangStrings.of("fr-FR", "Groupe")),
                List.of(Reference.of("fr.insee", "SU_1", "1", "StudyUnit")),
                List.of("http://id.insee.fr/operations/serie/s1001"),
                "insee:StatisticalOperationSeries",
                List.of(Reference.of("fr.insee", "LP_1", "1", "LogicalProduct")));

        Ddi3Response.Ddi3Item item = converter.toGroupItem(group, "group-type-uuid");

        assertThat(item.itemType()).isEqualTo("group-type-uuid");
        assertThat(item.agencyId()).isEqualTo("fr.insee");
        assertThat(item.identifier()).isEqualTo("GROUP_1");
        assertThat(item.version()).isEqualTo("1");
        assertThat(item.item())
                .contains("<ddi:Group")
                .contains(">Groupe<")
                .contains("<r:LogicalProductReference")
                .contains(">LP_1<")
                .contains(">SU_1<");
    }

    @Test
    void shouldConvertStudyUnitToDdi3ItemWithLogicalProductReference() {
        Ddi4StudyUnit studyUnit = new Ddi4StudyUnit(
                Ddi4StudyUnit.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:SU_1:1",
                "fr.insee",
                "SU_1",
                "1",
                new Citation(LangStrings.of("fr-FR", "Study Unit")),
                "http://id.insee.fr/operations/operation/op1",
                List.of(Reference.of("fr.insee", "PI_1", "1", "PhysicalInstance")),
                List.of(Reference.of("fr.insee", "LP_1", "1", "LogicalProduct")));

        Ddi3Response.Ddi3Item item = converter.toStudyUnitItem(studyUnit, "study-unit-type-uuid");

        assertThat(item.itemType()).isEqualTo("study-unit-type-uuid");
        assertThat(item.agencyId()).isEqualTo("fr.insee");
        assertThat(item.identifier()).isEqualTo("SU_1");
        assertThat(item.item())
                .contains("<ddi:StudyUnit")
                .contains("<r:LogicalProductReference")
                .contains(">LP_1<")
                .contains("<r:PhysicalInstanceReference")
                .contains(">PI_1<");
    }

    @Test
    void shouldHandleEmptyDdi4Response() {
        Ddi4Response ddi4 = new Ddi4Response("file:/jsonSchema.json", null, null, null, null, null, null, null);
        Ddi3Response result = converter.convertDdi4ToDdi3(ddi4);
        assertThat(result).isNotNull();
        assertThat(result.items()).isEmpty();
        assertThat(result.options().namedOptions()).containsExactly("RegisterOrReplace");
    }

    @Test
    void shouldBuildFragmentInstanceDocumentWithTopLevelReference() {
        String result = converter.convertDdi4ToDdi3Xml(physicalInstanceWithTopLevelReference());

        assertThat(result)
                .startsWith("<?xml version=\"1.0\" encoding=\"utf-8\"?>")
                .contains("<ddi:FragmentInstance")
                .contains("<ddi:TopLevelReference")
                .contains(">test-id<")
                .contains(">PhysicalInstance<");
    }

    @Test
    void shouldPrettyPrintTheFragmentInstanceDocument() {
        String result = converter.convertDdi4ToDdi3Xml(physicalInstanceWithTopLevelReference());

        assertThat(result)
                .doesNotContain("><")
                .containsPattern("\n {2}<ddi:TopLevelReference")
                .containsPattern("\n {4}<r:Agency");
    }

    /** A single physical instance, declared as the top-level reference of the response. */
    private static Ddi4Response physicalInstanceWithTopLevelReference() {
        Ddi4PhysicalInstance pi = new Ddi4PhysicalInstance(
                Ddi4PhysicalInstance.TYPE_NAME,
                CogsDate.ofDateTime("2025-01-21T13:48:46.363"),
                "urn:ddi:fr.insee:PhysicalInstance.test:1",
                "fr.insee",
                "test-id",
                "1",
                null,
                new Citation(LangStrings.of("fr-FR", "Test")),
                List.of(Reference.of("fr.insee", "test", "1", "DataRelationship")));
        Reference topLevelRef = Reference.of("fr.insee", "test-id", "1", "PhysicalInstance");
        return new Ddi4Response(
                "file:/jsonSchema.json", List.of(topLevelRef), List.of(pi), null, null, null, null, null);
    }

    /** Converts the response, which must yield exactly one DDI 3 item, and returns it. */
    @Test
    void shouldConvertEveryResourcePackageItemToDdi3AndBackUnchanged() {
        Ddi4Response ddi4 = resourcePackageSet();

        Ddi3Response ddi3 = converter.convertDdi4ToDdi3(ddi4);
        Ddi4Response roundTripped =
                new DDI3toDDI4ConverterServiceImpl(ITEM_TYPES).convertDdi3ToDdi4(ddi3, Ddi4Response.SCHEMA_ID);

        assertThat(roundTripped.resourcePackage()).isEqualTo(ddi4.resourcePackage());
        assertThat(roundTripped.codeListScheme()).isEqualTo(ddi4.codeListScheme());
        assertThat(roundTripped.codeListGroup()).isEqualTo(ddi4.codeListGroup());
        assertThat(roundTripped.categoryScheme()).isEqualTo(ddi4.categoryScheme());
        assertThat(roundTripped.categoryGroup()).isEqualTo(ddi4.categoryGroup());
    }

    @Test
    void shouldFileEveryResourcePackageItemUnderItsColecticaItemType() {
        Ddi3Response ddi3 = converter.convertDdi4ToDdi3(resourcePackageSet());

        assertThat(ddi3.items())
                .extracting(Ddi3Response.Ddi3Item::identifier, Ddi3Response.Ddi3Item::itemType)
                .containsExactlyInAnyOrder(
                        tuple("rp-1", ITEM_TYPES.get("ResourcePackage")),
                        tuple("cls-1", ITEM_TYPES.get("CodeListScheme")),
                        tuple("clg-1", ITEM_TYPES.get("CodeListGroup")),
                        tuple("cats-1", ITEM_TYPES.get("CategoryScheme")),
                        tuple("catg-1", ITEM_TYPES.get("CategoryGroup")));
    }

    @Test
    void shouldUseTheResourcePackageAsTopLevelReferenceOfTheDdi3Document() {
        String xml = converter.convertDdi4ToDdi3Xml(resourcePackageSet());

        assertThat(xml)
                .containsPattern("(?s)<ddi:TopLevelReference>.*<r:ID>rp-1</r:ID>.*"
                        + "<r:TypeOfObject>ResourcePackage</r:TypeOfObject>.*</ddi:TopLevelReference>");
    }

    @Test
    void shouldAcceptEveryResourcePackageItemFromTheWire() throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        Ddi4Response ddi4 = resourcePackageSet();

        Ddi4Response fromWire = mapper.readValue(mapper.writeValueAsString(ddi4), Ddi4Response.class);

        assertThat(fromWire).isEqualTo(ddi4);
    }

    private static Ddi4Response resourcePackageSet() {
        CogsDate versionDate = CogsDate.ofDateTime("2026-04-03T12:00:00Z");
        return new Ddi4Response(
                Ddi4Response.SCHEMA_ID,
                List.of(Reference.of("fr.insee", "rp-1", "1", Ddi4ResourcePackage.TYPE_NAME)),
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(new Ddi4ResourcePackage(
                        Ddi4ResourcePackage.TYPE_NAME,
                        versionDate,
                        "urn:ddi:fr.insee:rp-1:1",
                        "fr.insee",
                        "rp-1",
                        "1",
                        new Citation(LangStrings.of("fr-FR", "Listes mutualisées")),
                        new CodeValue("Mutualisé", "http://cv/rp"),
                        List.of(Reference.of("fr.insee", "cats-1", "1", Ddi4CategoryScheme.TYPE_NAME)),
                        List.of(Reference.of("fr.insee", "cls-1", "1", Ddi4CodeListScheme.TYPE_NAME)),
                        VERSION_RESPONSIBILITY)),
                List.of(new Ddi4CodeListScheme(
                        Ddi4CodeListScheme.TYPE_NAME,
                        versionDate,
                        "urn:ddi:fr.insee:cls-1:1",
                        "fr.insee",
                        "cls-1",
                        "1",
                        LangStrings.of("fr-FR", "Listes"),
                        List.of(Reference.of("fr.insee", "cl-1", "1", Ddi4CodeList.TYPE_NAME)),
                        List.of(Reference.of("fr.insee", "clg-1", "1", Ddi4CodeListGroup.TYPE_NAME)),
                        VERSION_RESPONSIBILITY)),
                List.of(new Ddi4CodeListGroup(
                        Ddi4CodeListGroup.TYPE_NAME,
                        versionDate,
                        "urn:ddi:fr.insee:clg-1:1",
                        "fr.insee",
                        "clg-1",
                        "1",
                        new CodeValue("Thème", "http://cv/clg"),
                        LangStrings.of("fr-FR", "GROUPE_LISTES"),
                        LangStrings.of("fr-FR", "Groupe de listes"),
                        List.of(Reference.of("fr.insee", "cl-1", "1", Ddi4CodeList.TYPE_NAME)),
                        List.of(Reference.of("fr.insee", "clg-2", "1", Ddi4CodeListGroup.TYPE_NAME)),
                        true,
                        VERSION_RESPONSIBILITY)),
                List.of(new Ddi4CategoryScheme(
                        Ddi4CategoryScheme.TYPE_NAME,
                        versionDate,
                        "urn:ddi:fr.insee:cats-1:1",
                        "fr.insee",
                        "cats-1",
                        "1",
                        LangStrings.of("fr-FR", "Catégories"),
                        List.of(Reference.of("fr.insee", "cat-1", "1", Ddi4Category.TYPE_NAME)),
                        List.of(Reference.of("fr.insee", "catg-1", "1", Ddi4CategoryGroup.TYPE_NAME)),
                        VERSION_RESPONSIBILITY)),
                List.of(new Ddi4CategoryGroup(
                        Ddi4CategoryGroup.TYPE_NAME,
                        versionDate,
                        "urn:ddi:fr.insee:catg-1:1",
                        "fr.insee",
                        "catg-1",
                        "1",
                        new CodeValue("Domaine", "http://cv/catg"),
                        LangStrings.of("fr-FR", "GROUPE_CATEGORIES"),
                        LangStrings.of("fr-FR", "Groupe de catégories"),
                        List.of(Reference.of("fr.insee", "cat-1", "1", Ddi4Category.TYPE_NAME)),
                        List.of(Reference.of("fr.insee", "catg-2", "1", Ddi4CategoryGroup.TYPE_NAME)),
                        false,
                        VERSION_RESPONSIBILITY)));
    }

    private Ddi3Response.Ddi3Item convertSingleItem(Ddi4Response ddi4) {
        Ddi3Response result = converter.convertDdi4ToDdi3(ddi4);

        assertThat(result.items()).hasSize(1);
        return result.items().get(0);
    }

    /**
     * Caractérisation : le document produit pour une PI, ses variables et une liste de codes avec
     * ses catégories. Même contenu, élément par élément, que l'ancien assemblage qui re-parsait
     * chaque fragment ; seuls les préfixes et la place des déclarations d'espaces de noms ont changé.
     */
    @Test
    void shouldBuildTheExpectedFragmentInstanceDocumentForAPhysicalInstanceWithACodeList() throws IOException {
        Ddi4Response ddi4 =
                new ObjectMapper().readValue(fixture("physical-instance-with-code-list.json"), Ddi4Response.class);

        String result = converter.convertDdi4ToDdi3Xml(ddi4);

        assertThat(result)
                .isEqualTo(new String(
                        fixture("physical-instance-with-code-list.ddi3.xml").readAllBytes(), StandardCharsets.UTF_8));
    }

    /**
     * Déclarer les espaces de noms sur chaque élément pesait près d'un tiers du document : 540 000
     * {@code xmlns:r} pour une liste de 45 000 codes.
     */
    @Test
    void shouldDeclareEachNamespaceOnceOnTheFragmentInstance() throws IOException {
        Ddi4Response ddi4 =
                new ObjectMapper().readValue(fixture("physical-instance-with-code-list.json"), Ddi4Response.class);

        String result = converter.convertDdi4ToDdi3Xml(ddi4);

        assertThat(result)
                .containsOnlyOnce("xmlns:r=\"ddi:reusable:3_3\"")
                .containsOnlyOnce("xmlns:l=\"ddi:logicalproduct:3_3\"")
                .containsOnlyOnce("xmlns:pi=\"ddi:physicalinstance:3_3\"")
                .contains("<ddi:FragmentInstance xmlns:ddi=\"ddi:instance:3_3\" xmlns:r=\"ddi:reusable:3_3\"");
    }

    private static InputStream fixture(String name) {
        return DDI4toDDI3ConverterServiceImplTest.class.getResourceAsStream("/ddi4-to-ddi3/" + name);
    }
}
