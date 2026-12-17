package fr.insee.rmes.modules.operations.legacy.model.documentations;

import fr.insee.rmes.Constants;
import fr.insee.rmes.graphdb.ontologies.DCMITYPE;
import fr.insee.rmes.graphdb.ontologies.GEO;
import fr.insee.rmes.graphdb.ontologies.INSEE;
import fr.insee.rmes.graphdb.ontologies.SDMX_MM;
import java.util.HashMap;
import java.util.Map;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.vocabulary.ORG;
import org.eclipse.rdf4j.model.vocabulary.XSD;

public enum RangeType {
    STRING(XSD.STRING, "TEXT"),
    RICHTEXT(DCMITYPE.TEXT, "RICH_TEXT"),
    ATTRIBUTE(SDMX_MM.REPORTED_ATTRIBUTE, "REPORTED_ATTRIBUTE"),
    DATE(XSD.DATE, "DATE"),
    ORGANIZATION(ORG.ORGANIZATION, "ORGANIZATION"),
    CODELIST(null, "CODE_LIST"),
    GEOGRAPHY(GEO.FEATURE, "GEOGRAPHY"),
    RUBRIQUE_SANS_OBJECT(INSEE.RUBRIQUE_SANS_OBJECT, "RUBRIQUE_SANS_OBJECT"),
    UNDEFINED(null, Constants.UNDEFINED);

    private final IRI rdfType;
    private final String jsonType;

    RangeType(IRI rdfType, String jsonType) {
        this.rdfType = rdfType;
        this.jsonType = jsonType;
    }

    public IRI getRdfType() {
        return rdfType;
    }

    public String getJsonType() {
        return jsonType;
    }

    private static Map<IRI, RangeType> lookupRdfType = new HashMap<>();
    private static Map<String, RangeType> lookupJsonType = new HashMap<>();

    static {
        // Populate out lookup when enum is created
        for (RangeType e : RangeType.values()) {
            lookupRdfType.put(e.getRdfType(), e);
            lookupJsonType.put(e.getJsonType(), e);
        }
    }

    /**
     * Get Enum type by RDF type
     * @param rdfType
     * @return
     */
    public static RangeType getEnumByRdfType(IRI rdfType) {
        if (rdfType.getNamespace().contains("/code")) {
            return RangeType.CODELIST;
        }
        return lookupRdfType.get(rdfType) != null ? lookupRdfType.get(rdfType) : UNDEFINED;
    }

    /**
     * Get Enum type by Json Type
     * @param jsonType
     * @return
     */
    public static RangeType getEnumByJsonType(String jsonType) {
        return lookupJsonType.get(jsonType) != null ? lookupJsonType.get(jsonType) : UNDEFINED;
    }
}
