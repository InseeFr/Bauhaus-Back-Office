package fr.insee.rmes.modules.ddi.physical_instances.domain.services;

import fr.insee.ddi.lifecycle33.instance.FragmentDocument;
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
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.port.clientside.DDI3toDDI4ConverterService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.xml.parsers.ParserConfigurationException;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;
import org.apache.xmlbeans.impl.common.SAXHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;

public class DDI3toDDI4ConverterServiceImpl implements DDI3toDDI4ConverterService {
    static final Logger logger = LoggerFactory.getLogger(DDI3toDDI4ConverterServiceImpl.class);

    private final Map<String, String> itemTypes;
    private final Lifecycle33ToDdi4 lifecycle33ToDdi4;

    public DDI3toDDI4ConverterServiceImpl(Map<String, String> itemTypes) {
        this(itemTypes, new Lifecycle33ToDdi4());
    }

    DDI3toDDI4ConverterServiceImpl(Map<String, String> itemTypes, Lifecycle33ToDdi4 lifecycle33ToDdi4) {
        this.itemTypes = itemTypes;
        this.lifecycle33ToDdi4 = lifecycle33ToDdi4;
    }

    @Override
    public Ddi4Response convertDdi3ToDdi4(Ddi3Response ddi3, String schemaUrl) {
        logger.info("Converting DDI3 to DDI4");

        List<Ddi4PhysicalInstance> physicalInstances = new ArrayList<>();
        List<Ddi4DataRelationship> dataRelationships = new ArrayList<>();
        List<Ddi4Variable> variables = new ArrayList<>();
        List<Ddi4CodeList> codeLists = new ArrayList<>();
        List<Ddi4Category> categories = new ArrayList<>();
        List<Ddi4ManagedMissingValuesRepresentation> managedMissingValuesRepresentations = new ArrayList<>();
        List<Ddi4ResourcePackage> resourcePackages = new ArrayList<>();
        List<Ddi4CodeListScheme> codeListSchemes = new ArrayList<>();
        List<Ddi4CodeListGroup> codeListGroups = new ArrayList<>();
        List<Ddi4CategoryScheme> categorySchemes = new ArrayList<>();
        List<Ddi4CategoryGroup> categoryGroups = new ArrayList<>();
        List<Reference> topLevelReferences = new ArrayList<>();

        if (ddi3.items() != null) {
            XmlOptions parseOptions = reusedReaderOptions();
            for (Ddi3Response.Ddi3Item item : ddi3.items()) {
                try {
                    FragmentDocument fragment =
                            FragmentDocument.Factory.parse(Ddi32Compatibility.asDdi33(item.item()), parseOptions);
                    String itemType = item.itemType();
                    if (itemTypes.get("PhysicalInstance").equals(itemType)) {
                        physicalInstances.add(lifecycle33ToDdi4.toPhysicalInstance(fragment));
                        topLevelReferences.add(
                                Reference.of(item.agencyId(), item.identifier(), item.version(), "PhysicalInstance"));
                    } else if (itemTypes.get("DataRelationship").equals(itemType)) {
                        dataRelationships.add(lifecycle33ToDdi4.toDataRelationship(fragment));
                    } else if (itemTypes.get("Variable").equals(itemType)) {
                        variables.add(lifecycle33ToDdi4.toVariable(fragment));
                    } else if (itemTypes.get("CodeList").equals(itemType)) {
                        codeLists.add(lifecycle33ToDdi4.toCodeList(fragment));
                    } else if (itemTypes.get("Category").equals(itemType)) {
                        categories.add(lifecycle33ToDdi4.toCategory(fragment));
                    } else if (itemType.equals(itemTypes.get("ManagedMissingValuesRepresentation"))) {
                        managedMissingValuesRepresentations.add(
                                lifecycle33ToDdi4.toManagedMissingValuesRepresentation(fragment));
                    } else if (itemType.equals(itemTypes.get("ResourcePackage"))) {
                        resourcePackages.add(lifecycle33ToDdi4.toResourcePackage(fragment));
                        topLevelReferences.add(
                                Reference.of(item.agencyId(), item.identifier(), item.version(), "ResourcePackage"));
                    } else if (itemType.equals(itemTypes.get("CodeListScheme"))) {
                        codeListSchemes.add(lifecycle33ToDdi4.toCodeListScheme(fragment));
                    } else if (itemType.equals(itemTypes.get("CodeListGroup"))) {
                        codeListGroups.add(lifecycle33ToDdi4.toCodeListGroup(fragment));
                    } else if (itemType.equals(itemTypes.get("CategoryScheme"))) {
                        categorySchemes.add(lifecycle33ToDdi4.toCategoryScheme(fragment));
                    } else if (itemType.equals(itemTypes.get("CategoryGroup"))) {
                        categoryGroups.add(lifecycle33ToDdi4.toCategoryGroup(fragment));
                    }
                } catch (XmlException e) {
                    logger.error("Error parsing DDI3 item of type {}", item.itemType(), e);
                    throw new RuntimeException("Error parsing DDI3 item", e);
                }
            }
        }

        return new Ddi4Response(
                schemaUrl,
                topLevelReferences.isEmpty() ? null : topLevelReferences,
                physicalInstances.isEmpty() ? null : physicalInstances,
                dataRelationships.isEmpty() ? null : dataRelationships,
                variables.isEmpty() ? null : variables,
                codeLists.isEmpty() ? null : codeLists,
                categories.isEmpty() ? null : categories,
                managedMissingValuesRepresentations.isEmpty() ? null : managedMissingValuesRepresentations,
                resourcePackages.isEmpty() ? null : resourcePackages,
                codeListSchemes.isEmpty() ? null : codeListSchemes,
                codeListGroups.isEmpty() ? null : codeListGroups,
                categorySchemes.isEmpty() ? null : categorySchemes,
                categoryGroups.isEmpty() ? null : categoryGroups);
    }

    /**
     * Options de lecture qui réutilisent un seul {@link XMLReader} pour tous les fragments d'une
     * conversion. Sans elles, {@code Factory.parse} crée un parseur SAX par fragment (scan
     * {@code ServiceLoader}, {@code Class.forName} en échec) : ~10× plus lent, soit plusieurs dizaines de
     * secondes pour les 31 000 Category d'une liste de sentinelles IRIS. Le lecteur n'est pas
     * thread-safe : un par conversion, jamais partagé. {@link SAXHelper} le configure comme XMLBeans le
     * fait par défaut (entités externes et DOCTYPE refusés).
     */
    private static XmlOptions reusedReaderOptions() {
        XmlOptions options = new XmlOptions();
        try {
            return options.setLoadUseXMLReader(SAXHelper.newXMLReader(options));
        } catch (SAXException | ParserConfigurationException e) {
            throw new IllegalStateException("Unable to create the SAX parser for DDI3 fragments", e);
        }
    }

    @Override
    public Ddi4CodeListScheme toCodeListScheme(String fragmentXml) {
        try {
            FragmentDocument fragment = FragmentDocument.Factory.parse(Ddi32Compatibility.asDdi33(fragmentXml));
            return lifecycle33ToDdi4.toCodeListScheme(fragment);
        } catch (XmlException e) {
            logger.error("Error parsing CodeListScheme fragment", e);
            throw new RuntimeException("Error parsing CodeListScheme fragment", e);
        }
    }

    @Override
    public Ddi4Group toGroup(String fragmentXml) {
        try {
            FragmentDocument fragment = FragmentDocument.Factory.parse(Ddi32Compatibility.asDdi33(fragmentXml));
            return lifecycle33ToDdi4.toGroup(fragment);
        } catch (XmlException e) {
            logger.error("Error parsing Group fragment", e);
            throw new RuntimeException("Error parsing Group fragment", e);
        }
    }

    @Override
    public Ddi4CategoryScheme toCategoryScheme(String fragmentXml) {
        try {
            FragmentDocument fragment = FragmentDocument.Factory.parse(Ddi32Compatibility.asDdi33(fragmentXml));
            return lifecycle33ToDdi4.toCategoryScheme(fragment);
        } catch (XmlException e) {
            logger.error("Error parsing CategoryScheme fragment", e);
            throw new RuntimeException("Error parsing CategoryScheme fragment", e);
        }
    }

    @Override
    public Ddi4VariableScheme toVariableScheme(String fragmentXml) {
        try {
            FragmentDocument fragment = FragmentDocument.Factory.parse(Ddi32Compatibility.asDdi33(fragmentXml));
            return lifecycle33ToDdi4.toVariableScheme(fragment);
        } catch (XmlException e) {
            logger.error("Error parsing VariableScheme fragment", e);
            throw new RuntimeException("Error parsing VariableScheme fragment", e);
        }
    }

    @Override
    public Ddi4LogicalProduct toLogicalProduct(String fragmentXml) {
        try {
            FragmentDocument fragment = FragmentDocument.Factory.parse(Ddi32Compatibility.asDdi33(fragmentXml));
            return lifecycle33ToDdi4.toLogicalProduct(fragment);
        } catch (XmlException e) {
            logger.error("Error parsing LogicalProduct fragment", e);
            throw new RuntimeException("Error parsing LogicalProduct fragment", e);
        }
    }

    @Override
    public Ddi4StudyUnit toStudyUnit(String fragmentXml) {
        try {
            FragmentDocument fragment = FragmentDocument.Factory.parse(Ddi32Compatibility.asDdi33(fragmentXml));
            return lifecycle33ToDdi4.toStudyUnit(fragment);
        } catch (XmlException e) {
            logger.error("Error parsing StudyUnit fragment", e);
            throw new RuntimeException("Error parsing StudyUnit fragment", e);
        }
    }

    @Override
    public Ddi4ManagedRepresentationScheme toManagedRepresentationScheme(String fragmentXml) {
        try {
            FragmentDocument fragment = FragmentDocument.Factory.parse(Ddi32Compatibility.asDdi33(fragmentXml));
            return lifecycle33ToDdi4.toManagedRepresentationScheme(fragment);
        } catch (XmlException e) {
            logger.error("Error parsing ManagedRepresentationScheme fragment", e);
            throw new RuntimeException("Error parsing ManagedRepresentationScheme fragment", e);
        }
    }

    @Override
    public Ddi4ManagedMissingValuesRepresentation toManagedMissingValuesRepresentation(String fragmentXml) {
        try {
            FragmentDocument fragment = FragmentDocument.Factory.parse(Ddi32Compatibility.asDdi33(fragmentXml));
            return lifecycle33ToDdi4.toManagedMissingValuesRepresentation(fragment);
        } catch (XmlException e) {
            logger.error("Error parsing ManagedMissingValuesRepresentation fragment", e);
            throw new RuntimeException("Error parsing ManagedMissingValuesRepresentation fragment", e);
        }
    }

    @Override
    public Ddi4CodeList toCodeList(String fragmentXml) {
        try {
            FragmentDocument fragment = FragmentDocument.Factory.parse(Ddi32Compatibility.asDdi33(fragmentXml));
            return lifecycle33ToDdi4.toCodeList(fragment);
        } catch (XmlException e) {
            logger.error("Error parsing CodeList fragment", e);
            throw new RuntimeException("Error parsing CodeList fragment", e);
        }
    }
}
