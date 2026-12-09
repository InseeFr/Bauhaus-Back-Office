package fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica;

import static fr.insee.rmes.domain.logging.LogSanitizer.forLog;
import static fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.ColecticaXml.GROUP_NS;
import static fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.ColecticaXml.REUSABLE_NS;
import static fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.ColecticaXml.STUDY_UNIT_NS;
import static fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica.ColecticaXml.XML_NS;

import fr.insee.rmes.colectica.client.ColecticaClient;
import fr.insee.rmes.colectica.client.ItemReference;
import fr.insee.rmes.colectica.client.dto.ColecticaItemResponse;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Citation;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.CogsDate;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Group;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4GroupResponse;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4Response;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Ddi4StudyUnit;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.LangString;
import fr.insee.rmes.modules.ddi.physical_instances.domain.model.Reference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.HttpClientErrorException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Lecture d'un Group et de ses StudyUnits sur leurs items Colectica, puis parsing direct du DDI 3.3
 * vers {@link Ddi4GroupResponse} (sans passer par le convertisseur générique).
 */
class ColecticaGroupSetReader {

    private static final Logger logger = LoggerFactory.getLogger(ColecticaGroupSetReader.class);

    private static final String AGENCY = "Agency";
    private static final String VERSION = "Version";

    private final ColecticaClient colecticaClient;
    private final String defaultLang;

    ColecticaGroupSetReader(ColecticaClient colecticaClient, String defaultLang) {
        this.colecticaClient = colecticaClient;
        this.defaultLang = defaultLang;
    }

    /**
     * Le Group et les StudyUnits qu'il classe, lus sur leurs items et non sur le ddiset : le miroir
     * des opérations réécrit le Group à version constante, et le ddiset rend alors l'état antérieur,
     * sans les StudyUnits classées depuis (même cause que l'issue #1151 pour {@code findGroup}).
     * Les StudyUnits suivent l'ordre des références du Group ; celles que Colectica ne connaît pas
     * sont ignorées.
     *
     * @return {@code null} si l'item du Group est vide ; un 404 remonte tel quel
     */
    Ddi4GroupResponse getGroup(String agencyId, String id) {
        logger.info("Fetching DDI4 Group {}/{} and its study units from Colectica items", forLog(agencyId), forLog(id));
        try {
            ColecticaItemResponse groupItem = colecticaClient.getItem(agencyId, id, null);
            if (groupItem == null
                    || groupItem.item() == null
                    || groupItem.item().isBlank()) {
                logger.error("Received empty item from Colectica API for group {}/{}", forLog(agencyId), forLog(id));
                return null;
            }
            Ddi4Group group = parseGroupElement(firstElement(groupItem.item(), GROUP_NS, "Group"));
            List<Ddi4StudyUnit> studyUnits = readStudyUnits(group.studyUnitReference());
            return new Ddi4GroupResponse(
                    Ddi4Response.SCHEMA_ID,
                    List.of(Reference.of(group.agency(), group.id(), group.version(), "Group")),
                    List.of(group),
                    studyUnits);
        } catch (HttpClientErrorException.NotFound e) {
            throw e;
        } catch (Exception e) {
            logger.error(
                    "Error processing Colectica API response for Group agencyId: {}, id: {}",
                    forLog(agencyId),
                    forLog(id),
                    e);
            throw new RuntimeException("Failed to process DDI Group response", e);
        }
    }

    private List<Ddi4StudyUnit> readStudyUnits(List<Reference> references) throws Exception {
        if (references == null || references.isEmpty()) {
            return List.of();
        }
        ColecticaItemResponse[] items = colecticaClient.getLatestItems(references.stream()
                .map(reference -> new ItemReference(reference.agency(), reference.id()))
                .toList());
        Map<String, ColecticaItemResponse> byId = new HashMap<>();
        for (ColecticaItemResponse item : items == null ? new ColecticaItemResponse[0] : items) {
            if (item != null && item.item() != null && !item.item().isBlank()) {
                byId.put(item.agencyId() + "|" + item.identifier(), item);
            }
        }
        List<Ddi4StudyUnit> studyUnits = new ArrayList<>();
        for (Reference reference : references) {
            ColecticaItemResponse item = byId.get(reference.agency() + "|" + reference.id());
            if (item == null) {
                logger.warn(
                        "Study unit {}/{} filed in its group is unknown to Colectica",
                        reference.agency(),
                        reference.id());
                continue;
            }
            studyUnits.add(parseStudyUnitElement(firstElement(item.item(), STUDY_UNIT_NS, "StudyUnit")));
        }
        return studyUnits;
    }

    private static Element firstElement(String fragmentXml, String namespace, String localName) throws Exception {
        Document doc = ColecticaXml.parse(ColecticaXml.stripLeadingGarbage(fragmentXml));
        NodeList nodes = doc.getElementsByTagNameNS(namespace, localName);
        if (nodes.getLength() == 0) {
            throw new IllegalStateException("No " + localName + " element in the Colectica item");
        }
        return (Element) nodes.item(0);
    }

    private Ddi4Group parseGroupElement(Element groupElement) {
        String versionDate = groupElement.getAttribute("versionDate");
        List<String> seriesIris = ColecticaXml.textContents(groupElement, REUSABLE_NS, "UserID");
        String typeOfGroup = ColecticaXml.textContent(groupElement, GROUP_NS, "TypeOfGroup");
        List<Reference> logicalProductReferences = parseReferences(groupElement, "LogicalProductReference");

        return new Ddi4Group(
                Ddi4Group.TYPE_NAME,
                versionDate.isEmpty() ? null : CogsDate.ofDateTime(versionDate),
                ColecticaXml.textContent(groupElement, REUSABLE_NS, "URN"),
                ColecticaXml.textContent(groupElement, REUSABLE_NS, AGENCY),
                ColecticaXml.textContent(groupElement, REUSABLE_NS, "ID"),
                ColecticaXml.textContent(groupElement, REUSABLE_NS, VERSION),
                ColecticaXml.textContent(groupElement, REUSABLE_NS, "VersionResponsibility"),
                parseCitation(groupElement),
                parseReferences(groupElement, "StudyUnitReference"),
                seriesIris.isEmpty() ? null : seriesIris,
                (typeOfGroup == null || typeOfGroup.isEmpty()) ? null : typeOfGroup,
                logicalProductReferences.isEmpty() ? null : logicalProductReferences);
    }

    private Ddi4StudyUnit parseStudyUnitElement(Element studyUnitElement) {
        String versionDate = studyUnitElement.getAttribute("versionDate");
        String operationIri = ColecticaXml.textContent(studyUnitElement, REUSABLE_NS, "UserID");

        return new Ddi4StudyUnit(
                Ddi4StudyUnit.TYPE_NAME,
                (versionDate == null || versionDate.isEmpty()) ? null : CogsDate.ofDateTime(versionDate),
                ColecticaXml.textContent(studyUnitElement, REUSABLE_NS, "URN"),
                ColecticaXml.textContent(studyUnitElement, REUSABLE_NS, AGENCY),
                ColecticaXml.textContent(studyUnitElement, REUSABLE_NS, "ID"),
                ColecticaXml.textContent(studyUnitElement, REUSABLE_NS, VERSION),
                parseCitation(studyUnitElement),
                (operationIri == null || operationIri.isEmpty()) ? null : operationIri,
                null);
    }

    /**
     * La citation complète : le titre dans chacune de ses langues, et les titres alternatifs.
     * <p>
     * Ce qui n'est pas relu ici est perdu à la réécriture suivante du Group — il est réenregistré
     * à chaque enregistrement de sa série ou de l'une de ses opérations.
     */
    private Citation parseCitation(Element parentElement) {
        NodeList citationNodes = parentElement.getElementsByTagNameNS(REUSABLE_NS, "Citation");
        if (citationNodes.getLength() == 0) {
            return null;
        }
        Element citation = (Element) citationNodes.item(0);

        List<LangString> titles = parseLangStrings(citation, "Title");
        List<LangString> alternateTitles = parseLangStrings(citation, "AlternateTitle");
        if (titles.isEmpty() && alternateTitles.isEmpty()) {
            return null;
        }
        return new Citation(titles.isEmpty() ? null : titles, alternateTitles.isEmpty() ? null : alternateTitles);
    }

    /** Les {@code r:String} de tous les éléments {@code elementName} de la citation, langue comprise. */
    private List<LangString> parseLangStrings(Element citation, String elementName) {
        List<LangString> values = new ArrayList<>();
        NodeList elements = citation.getElementsByTagNameNS(REUSABLE_NS, elementName);
        for (int i = 0; i < elements.getLength(); i++) {
            NodeList stringNodes = ((Element) elements.item(i)).getElementsByTagNameNS(REUSABLE_NS, "String");
            for (int j = 0; j < stringNodes.getLength(); j++) {
                Element stringElement = (Element) stringNodes.item(j);
                String lang = stringElement.getAttributeNS(XML_NS, "lang");
                values.add(new LangString(lang.isEmpty() ? defaultLang : lang, stringElement.getTextContent()));
            }
        }
        return values;
    }

    private List<Reference> parseReferences(Element groupElement, String elementName) {
        List<Reference> references = new ArrayList<>();
        NodeList refNodes = groupElement.getElementsByTagNameNS(REUSABLE_NS, elementName);
        for (int i = 0; i < refNodes.getLength(); i++) {
            Element refElement = (Element) refNodes.item(i);
            references.add(Reference.of(
                    ColecticaXml.textContent(refElement, REUSABLE_NS, AGENCY),
                    ColecticaXml.textContent(refElement, REUSABLE_NS, "ID"),
                    ColecticaXml.textContent(refElement, REUSABLE_NS, VERSION),
                    ColecticaXml.textContent(refElement, REUSABLE_NS, "TypeOfObject")));
        }
        return references;
    }
}
