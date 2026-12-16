package fr.insee.rmes.modules.ddi.physical_instances.domain.services;

import fr.insee.ddi.lifecycle33.group.GroupType;
import fr.insee.ddi.lifecycle33.group.ResourcePackageType;
import fr.insee.ddi.lifecycle33.instance.FragmentDocument;
import fr.insee.ddi.lifecycle33.logicalproduct.BaseLogicalProductType;
import fr.insee.ddi.lifecycle33.logicalproduct.CategoryGroupType;
import fr.insee.ddi.lifecycle33.logicalproduct.CategorySchemeType;
import fr.insee.ddi.lifecycle33.logicalproduct.CategoryType;
import fr.insee.ddi.lifecycle33.logicalproduct.CodeListGroupType;
import fr.insee.ddi.lifecycle33.logicalproduct.CodeListSchemeType;
import fr.insee.ddi.lifecycle33.logicalproduct.CodeListType;
import fr.insee.ddi.lifecycle33.logicalproduct.CodeType;
import fr.insee.ddi.lifecycle33.logicalproduct.DataRelationshipType;
import fr.insee.ddi.lifecycle33.logicalproduct.LevelType;
import fr.insee.ddi.lifecycle33.logicalproduct.LogicalProductType;
import fr.insee.ddi.lifecycle33.logicalproduct.LogicalRecordType;
import fr.insee.ddi.lifecycle33.logicalproduct.VariableRepresentationType;
import fr.insee.ddi.lifecycle33.logicalproduct.VariableSchemeType;
import fr.insee.ddi.lifecycle33.logicalproduct.VariableType;
import fr.insee.ddi.lifecycle33.logicalproduct.VariablesInRecordType;
import fr.insee.ddi.lifecycle33.physicalinstance.PhysicalInstanceType;
import fr.insee.ddi.lifecycle33.reusable.AbstractVersionableType;
import fr.insee.ddi.lifecycle33.reusable.BasedOnObjectType;
import fr.insee.ddi.lifecycle33.reusable.CitationType;
import fr.insee.ddi.lifecycle33.reusable.CodeRepresentationBaseType;
import fr.insee.ddi.lifecycle33.reusable.CodeValueType;
import fr.insee.ddi.lifecycle33.reusable.ContentType;
import fr.insee.ddi.lifecycle33.reusable.DateTimeRepresentationBaseType;
import fr.insee.ddi.lifecycle33.reusable.InternationalStringType;
import fr.insee.ddi.lifecycle33.reusable.LabelType;
import fr.insee.ddi.lifecycle33.reusable.ManagedMissingValuesRepresentationType;
import fr.insee.ddi.lifecycle33.reusable.NameType;
import fr.insee.ddi.lifecycle33.reusable.NumberRangeType;
import fr.insee.ddi.lifecycle33.reusable.NumberRangeValueType;
import fr.insee.ddi.lifecycle33.reusable.NumericRepresentationBaseType;
import fr.insee.ddi.lifecycle33.reusable.ReferenceType;
import fr.insee.ddi.lifecycle33.reusable.RepresentationType;
import fr.insee.ddi.lifecycle33.reusable.StringType;
import fr.insee.ddi.lifecycle33.reusable.StructuredStringType;
import fr.insee.ddi.lifecycle33.reusable.TextRepresentationBaseType;
import fr.insee.ddi.lifecycle33.reusable.TypeOfObjectType;
import fr.insee.ddi.lifecycle33.reusable.UserIDType;
import fr.insee.ddi.lifecycle33.studyunit.StudyUnitType;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.BasedOnObject;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Citation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Code;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CodeRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CodeValue;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CogsDate;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.DateTimeRepresentation;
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
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Variable;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4VariableScheme;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangString;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangStrings;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Level;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LogicalRecord;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.NumberRange;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.NumericRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.RangeValue;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.TextRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.ValueType;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.VariableRepresentation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.VariablesInRecord;
import java.util.ArrayList;
import java.util.List;
import javax.xml.namespace.QName;
import org.apache.xmlbeans.QNameSet;
import org.apache.xmlbeans.XmlCursor;
import org.apache.xmlbeans.XmlObject;
import org.purl.dc.elements.x11.SimpleLiteral;

public class Lifecycle33ToDdi4 {

    private static final String DDI_REUSABLE_NS = "ddi:reusable:3_3";
    private static final QName DC_DESCRIPTION = new QName("http://purl.org/dc/elements/1.1/", "description");

    /** {@code r:VersionResponsibility} de l'item, absent des fragments écrits avant sa prise en charge. */
    private static String readVersionResponsibility(AbstractVersionableType item) {
        return item.isSetVersionResponsibility() ? item.getVersionResponsibility() : null;
    }

    public Ddi4PhysicalInstance toPhysicalInstance(FragmentDocument doc) {
        PhysicalInstanceType pi = doc.getFragment().getPhysicalInstance();
        if (pi == null) {
            throw new IllegalArgumentException("Fragment does not contain a PhysicalInstance");
        }
        return new Ddi4PhysicalInstance(
                Ddi4PhysicalInstance.TYPE_NAME,
                CogsDate.ofDateTime(pi.xgetVersionDate().getStringValue()),
                pi.getURNArray(0).getStringValue(),
                pi.getAgencyArray(0),
                pi.getIDArray(0).getStringValue(),
                pi.getVersionArray(0),
                readBasedOnObject(pi.isSetBasedOnObject() ? pi.getBasedOnObject() : null),
                readCitation(pi.getCitation()),
                readDataRelationshipReferences(pi.getDataRelationshipReferenceArray()),
                readVersionResponsibility(pi));
    }

    public Ddi4DataRelationship toDataRelationship(FragmentDocument doc) {
        DataRelationshipType dr = doc.getFragment().getDataRelationship();
        if (dr == null) {
            throw new IllegalArgumentException("Fragment does not contain a DataRelationship");
        }
        return new Ddi4DataRelationship(
                Ddi4DataRelationship.TYPE_NAME,
                CogsDate.ofDateTime(dr.xgetVersionDate().getStringValue()),
                dr.getURNArray(0).getStringValue(),
                dr.getAgencyArray(0),
                dr.getIDArray(0).getStringValue(),
                dr.getVersionArray(0),
                readBasedOnObject(dr.isSetBasedOnObject() ? dr.getBasedOnObject() : null),
                readLabelOrName(
                        dr.sizeOfLabelArray() > 0 ? dr.getLabelArray(0) : null,
                        dr.sizeOfDataRelationshipNameArray() > 0 ? dr.getDataRelationshipNameArray(0) : null),
                readLogicalRecords(dr.getLogicalRecordArray()),
                readVersionResponsibility(dr));
    }

    public Ddi4Variable toVariable(FragmentDocument doc) {
        VariableType var = doc.getFragment().getVariable();
        if (var == null) {
            throw new IllegalArgumentException("Fragment does not contain a Variable");
        }
        return new Ddi4Variable(
                Ddi4Variable.TYPE_NAME,
                CogsDate.ofDateTime(var.xgetVersionDate().getStringValue()),
                var.getURNArray(0).getStringValue(),
                var.getAgencyArray(0),
                var.getIDArray(0).getStringValue(),
                var.getVersionArray(0),
                readBasedOnObject(var.isSetBasedOnObject() ? var.getBasedOnObject() : null),
                var.sizeOfVariableNameArray() > 0 ? readName(var.getVariableNameArray(0)) : null,
                var.sizeOfLabelArray() > 0 ? readLabel(var.getLabelArray(0)) : null,
                var.isSetDescription() ? readStructuredString(var.getDescription()) : null,
                readVariableRepresentation(var.getVariableRepresentation()),
                var.isSetIsGeographic() ? var.getIsGeographic() : null,
                readVersionResponsibility(var));
    }

    public Ddi4CodeList toCodeList(FragmentDocument doc) {
        CodeListType cl = doc.getFragment().getCodeList();
        if (cl == null) {
            throw new IllegalArgumentException("Fragment does not contain a CodeList");
        }
        List<Level> levels = new ArrayList<>();
        for (LevelType l : cl.getLevelArray()) {
            levels.add(new Level(
                    Level.TYPE_NAME,
                    l.getLevelNumber() != null ? l.getLevelNumber().intValue() : null,
                    l.sizeOfLevelNameArray() > 0 ? readName(l.getLevelNameArray(0)) : null,
                    l.isSetCategoryRelationship() ? l.getCategoryRelationship().toString() : null));
        }
        List<Code> codes = new ArrayList<>();
        for (CodeType c : cl.getCodeArray()) {
            codes.add(toCode(c));
        }
        return new Ddi4CodeList(
                Ddi4CodeList.TYPE_NAME,
                CogsDate.ofDateTime(cl.xgetVersionDate().getStringValue()),
                cl.getURNArray(0).getStringValue(),
                cl.getAgencyArray(0),
                cl.getIDArray(0).getStringValue(),
                cl.getVersionArray(0),
                readBasedOnObject(cl.getBasedOnObject()),
                cl.sizeOfLabelArray() > 0 ? readLabel(cl.getLabelArray(0)) : null,
                levels.isEmpty() ? null : levels,
                codes.isEmpty() ? null : codes,
                readVersionResponsibility(cl));
    }

    private Code toCode(CodeType c) {
        List<Code> children = new ArrayList<>();
        for (CodeType child : c.getCodeArray()) {
            children.add(toCode(child));
        }
        String agency = c.getAgencyArray(0);
        String id = c.getIDArray(0).getStringValue();
        String version = c.getVersionArray(0);
        return new Code(
                Code.TYPE_NAME,
                c.sizeOfURNArray() > 0
                        ? c.getURNArray(0).getStringValue()
                        : Reference.synthesizeUrn(agency, id, version),
                agency,
                id,
                version,
                readReference(c.getCategoryReference()),
                c.getValue() != null ? ValueType.of(c.getValue().getStringValue()) : null,
                children.isEmpty() ? null : children,
                c.getLevelNumber() != null ? c.getLevelNumber().intValue() : null);
    }

    public Ddi4CodeListScheme toCodeListScheme(FragmentDocument doc) {
        CodeListSchemeType scheme = doc.getFragment().getCodeListScheme();
        if (scheme == null) {
            throw new IllegalArgumentException("Fragment does not contain a CodeListScheme");
        }
        List<Reference> codeListReferences = new ArrayList<>();
        for (ReferenceType ref : scheme.getCodeListReferenceArray()) {
            codeListReferences.add(readReference(ref));
        }
        return new Ddi4CodeListScheme(
                Ddi4CodeListScheme.TYPE_NAME,
                CogsDate.ofDateTime(scheme.xgetVersionDate().getStringValue()),
                scheme.getURNArray(0).getStringValue(),
                scheme.getAgencyArray(0),
                scheme.getIDArray(0).getStringValue(),
                scheme.getVersionArray(0),
                scheme.sizeOfLabelArray() > 0 ? readLabel(scheme.getLabelArray(0)) : null,
                codeListReferences.isEmpty() ? null : codeListReferences,
                readSchemeReferences(scheme.getCodeListGroupReferenceArray()),
                readVersionResponsibility(scheme));
    }

    /**
     * QNames sous lesquels un membre d'un ManagedRepresentationScheme peut être référencé : la tête
     * du groupe de substitution {@code ManagedRepresentationReference} (données historiques) et ses
     * éléments concrets par type ({@code ManagedMissingValuesRepresentationReference}…). L'accesseur
     * généré {@code getManagedRepresentationReferenceArray} est inutilisable : son QNameSet est
     * erroné (partagé avec la propriété in-line {@code ManagedRepresentation}) et ne matche aucun de
     * ces éléments — d'où la sélection manuelle par QName.
     */
    private static final QNameSet MANAGED_REPRESENTATION_REFERENCE_QNAMES = QNameSet.forArray(new QName[] {
        new QName(DDI_REUSABLE_NS, "ManagedRepresentationReference"),
        new QName(DDI_REUSABLE_NS, "ManagedTextRepresentationReference"),
        new QName(DDI_REUSABLE_NS, "ManagedNumericRepresentationReference"),
        new QName(DDI_REUSABLE_NS, "ManagedDateTimeRepresentationReference"),
        new QName(DDI_REUSABLE_NS, "ManagedScaleRepresentationReference"),
        new QName(DDI_REUSABLE_NS, "ManagedMissingValuesRepresentationReference")
    });

    public Ddi4ManagedRepresentationScheme toManagedRepresentationScheme(FragmentDocument doc) {
        var scheme = doc.getFragment().getManagedRepresentationScheme();
        if (scheme == null) {
            throw new IllegalArgumentException("Fragment does not contain a ManagedRepresentationScheme");
        }
        List<Reference> managedRepresentationReferences = new ArrayList<>();
        for (XmlObject child : scheme.selectChildren(MANAGED_REPRESENTATION_REFERENCE_QNAMES)) {
            managedRepresentationReferences.add(readReference((ReferenceType) child));
        }
        return new Ddi4ManagedRepresentationScheme(
                Ddi4ManagedRepresentationScheme.TYPE_NAME,
                CogsDate.ofDateTime(scheme.xgetVersionDate().getStringValue()),
                scheme.getURNArray(0).getStringValue(),
                scheme.getAgencyArray(0),
                scheme.getIDArray(0).getStringValue(),
                scheme.getVersionArray(0),
                scheme.sizeOfLabelArray() > 0 ? readLabel(scheme.getLabelArray(0)) : null,
                managedRepresentationReferences.isEmpty() ? null : managedRepresentationReferences);
    }

    public Ddi4ManagedMissingValuesRepresentation toManagedMissingValuesRepresentation(FragmentDocument doc) {
        ManagedMissingValuesRepresentationType mmvr = doc.getFragment().getManagedMissingValuesRepresentation();
        if (mmvr == null) {
            throw new IllegalArgumentException("Fragment does not contain a ManagedMissingValuesRepresentation");
        }
        List<CodeRepresentation> missingCodeRepresentations = new ArrayList<>();
        for (CodeRepresentationBaseType rep : mmvr.getMissingCodeRepresentationArray()) {
            Reference clRef = rep.isSetCodeListReference() ? readReference(rep.getCodeListReference()) : null;
            missingCodeRepresentations.add(
                    new CodeRepresentation(CodeRepresentation.TYPE_NAME, rep.getBlankIsMissingValue(), clRef));
        }
        return new Ddi4ManagedMissingValuesRepresentation(
                Ddi4ManagedMissingValuesRepresentation.TYPE_NAME,
                mmvr.isSetVersionDate()
                        ? CogsDate.ofDateTime(mmvr.xgetVersionDate().getStringValue())
                        : null,
                mmvr.getURNArray(0).getStringValue(),
                mmvr.getAgencyArray(0),
                mmvr.getIDArray(0).getStringValue(),
                mmvr.getVersionArray(0),
                mmvr.sizeOfLabelArray() > 0 ? readLabel(mmvr.getLabelArray(0)) : null,
                missingCodeRepresentations.isEmpty() ? null : missingCodeRepresentations,
                readVersionResponsibility(mmvr));
    }

    public Ddi4CategoryScheme toCategoryScheme(FragmentDocument doc) {
        CategorySchemeType scheme = doc.getFragment().getCategoryScheme();
        if (scheme == null) {
            throw new IllegalArgumentException("Fragment does not contain a CategoryScheme");
        }
        List<Reference> categoryReferences = new ArrayList<>();
        for (ReferenceType ref : scheme.getCategoryReferenceArray()) {
            categoryReferences.add(readReference(ref));
        }
        return new Ddi4CategoryScheme(
                Ddi4CategoryScheme.TYPE_NAME,
                CogsDate.ofDateTime(scheme.xgetVersionDate().getStringValue()),
                scheme.getURNArray(0).getStringValue(),
                scheme.getAgencyArray(0),
                scheme.getIDArray(0).getStringValue(),
                scheme.getVersionArray(0),
                scheme.sizeOfLabelArray() > 0 ? readLabel(scheme.getLabelArray(0)) : null,
                categoryReferences.isEmpty() ? null : categoryReferences,
                readSchemeReferences(scheme.getCategoryGroupReferenceArray()),
                readVersionResponsibility(scheme));
    }

    public Ddi4VariableScheme toVariableScheme(FragmentDocument doc) {
        VariableSchemeType scheme = doc.getFragment().getVariableScheme();
        if (scheme == null) {
            throw new IllegalArgumentException("Fragment does not contain a VariableScheme");
        }
        List<Reference> variableReferences = new ArrayList<>();
        for (ReferenceType ref : scheme.getVariableReferenceArray()) {
            variableReferences.add(readReference(ref));
        }
        List<Reference> variableGroupReferences = new ArrayList<>();
        for (ReferenceType ref : scheme.getVariableGroupReferenceArray()) {
            variableGroupReferences.add(readReference(ref));
        }
        String name = scheme.sizeOfVariableSchemeNameArray() > 0
                        && scheme.getVariableSchemeNameArray(0).sizeOfStringArray() > 0
                ? scheme.getVariableSchemeNameArray(0).getStringArray(0).getStringValue()
                : null;
        return new Ddi4VariableScheme(
                Ddi4VariableScheme.TYPE_NAME,
                CogsDate.ofDateTime(scheme.xgetVersionDate().getStringValue()),
                scheme.getURNArray(0).getStringValue(),
                scheme.getAgencyArray(0),
                scheme.getIDArray(0).getStringValue(),
                scheme.getVersionArray(0),
                scheme.sizeOfLabelArray() > 0 ? readLabel(scheme.getLabelArray(0)) : null,
                variableReferences.isEmpty() ? null : variableReferences,
                name,
                variableGroupReferences.isEmpty() ? null : variableGroupReferences);
    }

    /**
     * Parses a DDI 3.3 {@code <LogicalProduct>} fragment. The element is a substitution-group member
     * of {@code BaseLogicalProduct} — the only logical-product element the generated
     * {@code FragmentType} exposes — so it is read through the head element and re-typed, the mirror
     * image of what {@link Ddi4ToLifecycle33#toLogicalProduct} does when serializing.
     */
    public Ddi4LogicalProduct toLogicalProduct(FragmentDocument doc) {
        BaseLogicalProductType base = doc.getFragment().getBaseLogicalProduct();
        if (base == null) {
            throw new IllegalArgumentException("Fragment does not contain a LogicalProduct");
        }
        LogicalProductType lp = (LogicalProductType) base.changeType(LogicalProductType.type);
        return new Ddi4LogicalProduct(
                Ddi4LogicalProduct.TYPE_NAME,
                CogsDate.ofDateTime(lp.xgetVersionDate().getStringValue()),
                lp.getURNArray(0).getStringValue(),
                lp.getAgencyArray(0),
                lp.getIDArray(0).getStringValue(),
                lp.getVersionArray(0),
                lp.sizeOfLabelArray() > 0 ? readLabel(lp.getLabelArray(0)) : null,
                readSchemeReferences(lp.getCodeListSchemeReferenceArray()),
                readSchemeReferences(lp.getCategorySchemeReferenceArray()),
                readSchemeReferences(lp.getVariableSchemeReferenceArray()),
                readSchemeReferences(lp.getManagedRepresentationSchemeReferenceArray()));
    }

    private static List<Reference> readSchemeReferences(ReferenceType[] refs) {
        List<Reference> references = new ArrayList<>();
        for (ReferenceType ref : refs) {
            references.add(readReference(ref));
        }
        return references.isEmpty() ? null : references;
    }

    public Ddi4CodeListGroup toCodeListGroup(FragmentDocument doc) {
        CodeListGroupType group = doc.getFragment().getCodeListGroup();
        if (group == null) {
            throw new IllegalArgumentException("Fragment does not contain a CodeListGroup");
        }
        return new Ddi4CodeListGroup(
                Ddi4CodeListGroup.TYPE_NAME,
                CogsDate.ofDateTime(group.xgetVersionDate().getStringValue()),
                group.getURNArray(0).getStringValue(),
                group.getAgencyArray(0),
                group.getIDArray(0).getStringValue(),
                group.getVersionArray(0),
                readCodeValue(group.getTypeOfCodeListGroup()),
                group.sizeOfCodeListGroupNameArray() > 0 ? readName(group.getCodeListGroupNameArray(0)) : null,
                group.sizeOfLabelArray() > 0 ? readLabel(group.getLabelArray(0)) : null,
                readSchemeReferences(group.getCodeListReferenceArray()),
                readSchemeReferences(group.getCodeListGroupReferenceArray()),
                group.isSetIsOrdered() ? group.getIsOrdered() : null,
                readVersionResponsibility(group));
    }

    public Ddi4CategoryGroup toCategoryGroup(FragmentDocument doc) {
        CategoryGroupType group = doc.getFragment().getCategoryGroup();
        if (group == null) {
            throw new IllegalArgumentException("Fragment does not contain a CategoryGroup");
        }
        return new Ddi4CategoryGroup(
                Ddi4CategoryGroup.TYPE_NAME,
                CogsDate.ofDateTime(group.xgetVersionDate().getStringValue()),
                group.getURNArray(0).getStringValue(),
                group.getAgencyArray(0),
                group.getIDArray(0).getStringValue(),
                group.getVersionArray(0),
                readCodeValue(group.getTypeOfCategoryGroup()),
                group.sizeOfCategoryGroupNameArray() > 0 ? readName(group.getCategoryGroupNameArray(0)) : null,
                group.sizeOfLabelArray() > 0 ? readLabel(group.getLabelArray(0)) : null,
                readSchemeReferences(group.getCategoryReferenceArray()),
                readSchemeReferences(group.getCategoryGroupReferenceArray()),
                group.isSetIsOrdered() ? group.getIsOrdered() : null,
                readVersionResponsibility(group));
    }

    public Ddi4ResourcePackage toResourcePackage(FragmentDocument doc) {
        ResourcePackageType resourcePackage = doc.getFragment().getResourcePackage();
        if (resourcePackage == null) {
            throw new IllegalArgumentException("Fragment does not contain a ResourcePackage");
        }
        return new Ddi4ResourcePackage(
                Ddi4ResourcePackage.TYPE_NAME,
                CogsDate.ofDateTime(resourcePackage.xgetVersionDate().getStringValue()),
                resourcePackage.getURNArray(0).getStringValue(),
                resourcePackage.getAgencyArray(0),
                resourcePackage.getIDArray(0).getStringValue(),
                resourcePackage.getVersionArray(0),
                readCitation(resourcePackage.getCitation()),
                readCodeValue(resourcePackage.getTypeOfResourcePackage()),
                readSchemeReferences(resourcePackage.getCategorySchemeReferenceArray()),
                readSchemeReferences(resourcePackage.getCodeListSchemeReferenceArray()),
                readVersionResponsibility(resourcePackage));
    }

    private static CodeValue readCodeValue(CodeValueType codeValue) {
        if (codeValue == null) return null;
        return new CodeValue(
                codeValue.getStringValue(),
                codeValue.isSetControlledVocabularyID() ? codeValue.getControlledVocabularyID() : null);
    }

    public Ddi4Category toCategory(FragmentDocument doc) {
        CategoryType cat = doc.getFragment().getCategory();
        if (cat == null) {
            throw new IllegalArgumentException("Fragment does not contain a Category");
        }
        return new Ddi4Category(
                Ddi4Category.TYPE_NAME,
                CogsDate.ofDateTime(cat.xgetVersionDate().getStringValue()),
                cat.getURNArray(0).getStringValue(),
                cat.getAgencyArray(0),
                cat.getIDArray(0).getStringValue(),
                cat.getVersionArray(0),
                readBasedOnObject(cat.getBasedOnObject()),
                cat.sizeOfLabelArray() > 0 ? readLabel(cat.getLabelArray(0)) : null,
                readVersionResponsibility(cat));
    }

    public Ddi4Group toGroup(FragmentDocument doc) {
        GroupType group = doc.getFragment().getGroup();
        if (group == null) {
            throw new IllegalArgumentException("Fragment does not contain a Group");
        }
        List<String> seriesIris = new ArrayList<>();
        for (UserIDType userId : group.getUserIDList()) {
            seriesIris.add(userId.getStringValue());
        }
        List<Reference> suRefs = new ArrayList<>();
        for (ReferenceType ref : group.getStudyUnitReferenceArray()) {
            suRefs.add(readReference(ref));
        }
        List<Reference> logicalProductRefs = new ArrayList<>();
        for (ReferenceType ref : group.getLogicalProductReferenceArray()) {
            logicalProductRefs.add(readReference(ref));
        }
        return new Ddi4Group(
                Ddi4Group.TYPE_NAME,
                CogsDate.ofDateTime(group.xgetVersionDate().getStringValue()),
                group.getURNArray(0).getStringValue(),
                group.getAgencyArray(0),
                group.getIDArray(0).getStringValue(),
                group.getVersionArray(0),
                readVersionResponsibility(group),
                readCitation(group.getCitation()),
                suRefs,
                seriesIris.isEmpty() ? null : seriesIris,
                group.getTypeOfGroup() != null ? group.getTypeOfGroup().getStringValue() : null,
                logicalProductRefs.isEmpty() ? null : logicalProductRefs);
    }

    public Ddi4StudyUnit toStudyUnit(FragmentDocument doc) {
        StudyUnitType su = doc.getFragment().getStudyUnit();
        if (su == null) {
            throw new IllegalArgumentException("Fragment does not contain a StudyUnit");
        }
        String operationIri = su.sizeOfUserIDArray() > 0 ? su.getUserIDArray(0).getStringValue() : null;
        List<Reference> piRefs = new ArrayList<>();
        for (ReferenceType ref : su.getPhysicalInstanceReferenceArray()) {
            piRefs.add(readReference(ref));
        }
        List<Reference> logicalProductRefs = new ArrayList<>();
        for (ReferenceType ref : su.getLogicalProductReferenceArray()) {
            logicalProductRefs.add(readReference(ref));
        }
        return new Ddi4StudyUnit(
                Ddi4StudyUnit.TYPE_NAME,
                CogsDate.ofDateTime(su.xgetVersionDate().getStringValue()),
                su.getURNArray(0).getStringValue(),
                su.getAgencyArray(0),
                su.getIDArray(0).getStringValue(),
                su.getVersionArray(0),
                readCitation(su.getCitation()),
                operationIri,
                piRefs.isEmpty() ? null : piRefs,
                logicalProductRefs.isEmpty() ? null : logicalProductRefs,
                readVersionResponsibility(su));
    }

    private static BasedOnObject readBasedOnObject(BasedOnObjectType source) {
        if (source == null || source.sizeOfBasedOnReferenceArray() == 0) return null;
        List<Reference> refs = new ArrayList<>();
        for (ReferenceType ref : source.getBasedOnReferenceArray()) {
            refs.add(readReference(ref));
        }
        return BasedOnObject.of(refs);
    }

    private static List<Reference> readDataRelationshipReferences(ReferenceType[] refs) {
        if (refs == null || refs.length == 0) return null;
        List<Reference> result = new ArrayList<>();
        for (ReferenceType ref : refs) {
            result.add(readReference(ref));
        }
        return result;
    }

    private static String typeOfObjectAsString(ReferenceType ref) {
        TypeOfObjectType.Enum typeEnum = ref.getTypeOfObject();
        return typeEnum != null ? typeEnum.toString() : null;
    }

    private static VariableRepresentation readVariableRepresentation(VariableRepresentationType vr) {
        if (vr == null) return null;
        /* Une VariableRepresentation peut ne porter aucune ValueRepresentation : chaque lecteur
        rend alors null, comme le nom local de l'élément qui les départage. */
        RepresentationType rep = vr.isSetValueRepresentation() ? vr.getValueRepresentation() : null;
        String repName = elementLocalName(rep);
        return new VariableRepresentation(
                vr.isSetVariableRole() && vr.getVariableRole() != null
                        ? vr.getVariableRole().getStringValue()
                        : null,
                "CodeRepresentation".equals(repName) ? readCodeRepresentation(rep) : null,
                "NumericRepresentation".equals(repName) ? readNumericRepresentation(rep) : null,
                "DateTimeRepresentation".equals(repName) ? readDateTimeRepresentation(rep) : null,
                "TextRepresentation".equals(repName) ? readTextRepresentation(rep) : null,
                vr.isSetMissingValuesReference() ? readReference(vr.getMissingValuesReference()) : null);
    }

    private static String elementLocalName(RepresentationType rep) {
        if (rep == null) return null;
        try (XmlCursor cursor = rep.newCursor()) {
            return cursor.getName() != null ? cursor.getName().getLocalPart() : null;
        }
    }

    private static CodeRepresentation readCodeRepresentation(RepresentationType rep) {
        if (rep == null) return null;
        CodeRepresentationBaseType codeRep =
                (CodeRepresentationBaseType) rep.changeType(CodeRepresentationBaseType.type);
        Reference clRef = codeRep.isSetCodeListReference() ? readReference(codeRep.getCodeListReference()) : null;
        return new CodeRepresentation(CodeRepresentation.TYPE_NAME, codeRep.getBlankIsMissingValue(), clRef);
    }

    private static Reference readReference(ReferenceType ref) {
        if (ref == null) return null;
        String agency = ref.sizeOfAgencyArray() > 0 ? ref.getAgencyArray(0) : null;
        String id = ref.sizeOfIDArray() > 0 ? ref.getIDArray(0).getStringValue() : null;
        String version = ref.sizeOfVersionArray() > 0 ? ref.getVersionArray(0) : null;
        String type = typeOfObjectAsString(ref);
        return Reference.of(agency, id, version, type);
    }

    private static NumericRepresentation readNumericRepresentation(RepresentationType rep) {
        if (rep == null) return null;
        NumericRepresentationBaseType numRep =
                (NumericRepresentationBaseType) rep.changeType(NumericRepresentationBaseType.type);
        NumberRange numberRange = null;
        if (numRep.sizeOfNumberRangeArray() > 0) {
            NumberRangeType nrt = numRep.getNumberRangeArray(0);
            RangeValue low = nrt.isSetLow() ? toRangeValue(nrt.getLow()) : null;
            RangeValue high = nrt.isSetHigh() ? toRangeValue(nrt.getHigh()) : null;
            numberRange = new NumberRange(low, high);
        }
        CodeValue typeCode = numRep.isSetNumericTypeCode() && numRep.getNumericTypeCode() != null
                ? CodeValue.numericType(numRep.getNumericTypeCode().getStringValue())
                : null;
        return new NumericRepresentation(NumericRepresentation.TYPE_NAME, typeCode, numberRange);
    }

    private static RangeValue toRangeValue(NumberRangeValueType v) {
        String text = v.getStringValue();
        Double value = (text == null || text.isEmpty()) ? null : Double.parseDouble(text);
        return new RangeValue(v.getIsInclusive(), value);
    }

    private static DateTimeRepresentation readDateTimeRepresentation(RepresentationType rep) {
        if (rep == null) return null;
        DateTimeRepresentationBaseType dt =
                (DateTimeRepresentationBaseType) rep.changeType(DateTimeRepresentationBaseType.type);
        CodeValue typeCode = dt.getDateTypeCode() != null
                ? CodeValue.dateType(dt.getDateTypeCode().getStringValue())
                : null;
        String format = dt.isSetDateFieldFormat() && dt.getDateFieldFormat() != null
                ? dt.getDateFieldFormat().getStringValue()
                : null;
        return new DateTimeRepresentation(DateTimeRepresentation.TYPE_NAME, typeCode, format);
    }

    private static TextRepresentation readTextRepresentation(RepresentationType rep) {
        if (rep == null) return null;
        TextRepresentationBaseType txt = (TextRepresentationBaseType) rep.changeType(TextRepresentationBaseType.type);
        Integer minLength = txt.isSetMinLength() && txt.getMinLength() != null
                ? txt.getMinLength().intValueExact()
                : null;
        Integer maxLength = txt.isSetMaxLength() && txt.getMaxLength() != null
                ? txt.getMaxLength().intValueExact()
                : null;
        String regExp = txt.isSetRegExp() ? txt.getRegExp() : null;
        return new TextRepresentation(
                TextRepresentation.TYPE_NAME, maxLength, minLength, regExp, txt.getBlankIsMissingValue());
    }

    private static List<LangString> readStructuredString(StructuredStringType struct) {
        if (struct == null || struct.sizeOfContentArray() == 0) return null;
        List<LangString> langStrings = new ArrayList<>();
        for (ContentType content : struct.getContentArray()) {
            langStrings.add(new LangString(content.getLang(), readContentText(content)));
        }
        return langStrings;
    }

    private static LogicalRecord readLogicalRecord(LogicalRecordType lr) {
        if (lr == null) return null;
        return new LogicalRecord(
                LogicalRecord.TYPE_NAME,
                lr.getURNArray(0).getStringValue(),
                lr.getAgencyArray(0),
                lr.getIDArray(0).getStringValue(),
                lr.getVersionArray(0),
                readLabelOrName(
                        lr.sizeOfLabelArray() > 0 ? lr.getLabelArray(0) : null,
                        lr.sizeOfLogicalRecordNameArray() > 0 ? lr.getLogicalRecordNameArray(0) : null),
                readVariablesInRecord(lr.getVariablesInRecord()));
    }

    private static List<LogicalRecord> readLogicalRecords(LogicalRecordType[] lrs) {
        if (lrs == null || lrs.length == 0) return null;
        List<LogicalRecord> result = new ArrayList<>();
        for (LogicalRecordType lr : lrs) {
            result.add(readLogicalRecord(lr));
        }
        return result;
    }

    private static VariablesInRecord readVariablesInRecord(VariablesInRecordType vir) {
        if (vir == null || vir.sizeOfVariableUsedReferenceArray() == 0) return null;
        List<Reference> refs = new ArrayList<>();
        for (ReferenceType ref : vir.getVariableUsedReferenceArray()) {
            refs.add(readReference(ref));
        }
        return new VariablesInRecord(refs);
    }

    private static List<LangString> readLabelOrName(LabelType label, NameType name) {
        List<LangString> fromLabel = readLabel(label);
        if (fromLabel != null) return fromLabel;
        return readName(name);
    }

    private static List<LangString> readLabel(LabelType label) {
        if (label == null || label.sizeOfContentArray() == 0) return null;
        List<LangString> langStrings = new ArrayList<>();
        for (ContentType content : label.getContentArray()) {
            langStrings.add(new LangString(content.getLang(), readContentText(content)));
        }
        return langStrings;
    }

    private static List<LangString> readName(NameType name) {
        if (name == null || name.sizeOfStringArray() == 0) return null;
        StringType s = name.getStringArray(0);
        return LangStrings.of(s.getLang(), s.getStringValue());
    }

    private static String readContentText(ContentType content) {
        try (XmlCursor cursor = content.newCursor()) {
            cursor.toFirstContentToken();
            return cursor.isText() ? cursor.getChars() : "";
        }
    }

    /**
     * Titre et titres alternatifs, chacun dans toutes ses langues. Un item relu ici peut être
     * réenregistré tel quel ({@code RegisterOrReplace} à version égale) : ce que cette lecture
     * laisse tomber est effacé de l'item à la réécriture.
     */
    private static Citation readCitation(CitationType citation) {
        if (citation == null) return null;
        List<LangString> titles = new ArrayList<>();
        if (citation.isSetTitle()) {
            for (StringType s : citation.getTitle().getStringList()) {
                titles.add(new LangString(s.getLang(), s.getStringValue()));
            }
        }
        List<LangString> alternateTitles = new ArrayList<>();
        for (InternationalStringType alternateTitle : citation.getAlternateTitleList()) {
            for (StringType s : alternateTitle.getStringList()) {
                alternateTitles.add(new LangString(s.getLang(), s.getStringValue()));
            }
        }
        List<LangString> descriptions = new ArrayList<>();
        for (SimpleLiteral literal : citation.getAnyList()) {
            try (XmlCursor cursor = literal.newCursor()) {
                if (DC_DESCRIPTION.equals(cursor.getName())) {
                    descriptions.add(new LangString(literal.getLang(), cursor.getTextValue()));
                }
            }
        }
        if (titles.isEmpty() && alternateTitles.isEmpty() && descriptions.isEmpty()) return null;
        return new Citation(
                titles.isEmpty() ? null : titles,
                alternateTitles.isEmpty() ? null : alternateTitles,
                descriptions.isEmpty() ? null : descriptions);
    }
}
