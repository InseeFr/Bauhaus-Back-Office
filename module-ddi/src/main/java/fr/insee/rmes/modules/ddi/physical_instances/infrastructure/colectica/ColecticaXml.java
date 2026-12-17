package fr.insee.rmes.modules.ddi.physical_instances.infrastructure.colectica;

import fr.insee.rmes.colectica.client.dto.GetDescriptionsRequest;
import fr.insee.rmes.domain.xml.SecureXml;
import java.io.IOException;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Plomberie XML partagée par les adaptateurs Colectica : conversions DOM ↔ String et petits
 * lecteurs de fragments DDI 3.3, tous bâtis sur les fabriques durcies contre XXE de
 * {@link SecureXml}.
 */
final class ColecticaXml {

    private static final Logger logger = LoggerFactory.getLogger(ColecticaXml.class);

    static final String REUSABLE_NS = "ddi:reusable:3_3";
    private static final String DUBLIN_CORE_NS = "http://purl.org/dc/elements/1.1/";
    static final String GROUP_NS = "ddi:group:3_3";
    static final String STUDY_UNIT_NS = "ddi:studyunit:3_3";
    static final String XML_NS = "http://www.w3.org/XML/1998/namespace";

    private ColecticaXml() {}

    static Document parse(String xml) throws ParserConfigurationException, SAXException, IOException {
        return SecureXml.parse(xml);
    }

    /** Sérialise un nœud DOM en XML, sans déclaration {@code <?xml …?>}. */
    static String toXmlString(Node node) throws TransformerException {
        Transformer transformer = SecureXml.transformerFactory().newTransformer();
        transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
        StringWriter writer = new StringWriter();
        transformer.transform(new DOMSource(node), new StreamResult(writer));
        return writer.toString();
    }

    /** Contenu textuel du premier descendant portant ce namespace et ce nom local, {@code null} sinon. */
    static String textContent(Element parent, String namespaceUri, String localName) {
        NodeList nodes = parent.getElementsByTagNameNS(namespaceUri, localName);
        return nodes.getLength() > 0 ? nodes.item(0).getTextContent() : null;
    }

    /** Contenus textuels non vides (nettoyés) de tous les descendants portant ce namespace et ce nom local. */
    static List<String> textContents(Element parent, String namespaceUri, String localName) {
        NodeList nodes = parent.getElementsByTagNameNS(namespaceUri, localName);
        List<String> values = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            String text = nodes.item(i).getTextContent();
            if (text != null && !text.isBlank()) {
                values.add(text.trim());
            }
        }
        return values;
    }

    /**
     * Les {@code r:UserID} portés par un fragment DDI 3.3 (IRI de série d'un Group, IRI d'opération
     * d'une StudyUnit). Liste vide si le XML est absent ou illisible — l'appelant décide s'il filtre
     * les valeurs vides.
     */
    static List<String> userIds(String xml) {
        if (xml == null || xml.isBlank()) {
            return List.of();
        }
        try {
            NodeList userIdNodes = parse(xml).getElementsByTagNameNS(REUSABLE_NS, "UserID");
            List<String> userIds = new ArrayList<>();
            for (int i = 0; i < userIdNodes.getLength(); i++) {
                String text = userIdNodes.item(i).getTextContent();
                if (text != null) {
                    userIds.add(text.trim());
                }
            }
            return userIds;
        } catch (Exception e) {
            logger.warn("Failed to parse XML to extract UserIDs", e);
            return List.of();
        }
    }

    /**
     * Les titres alternatifs ({@code r:AlternateTitle}, toutes langues confondues, sans doublon) de la
     * citation d'un fragment DDI 3.3 — le sigle d'un Group ou d'une StudyUnit. Liste vide quand le
     * XML est absent, illisible ou sans citation.
     */
    static List<String> alternateTitles(String xml) {
        if (xml == null || xml.isBlank()) {
            return List.of();
        }
        try {
            NodeList citations = parse(xml).getElementsByTagNameNS(REUSABLE_NS, "Citation");
            if (citations.getLength() == 0) {
                return List.of();
            }
            Element citation = (Element) citations.item(0);
            NodeList alternateTitles = citation.getElementsByTagNameNS(REUSABLE_NS, "AlternateTitle");
            Set<String> values = new LinkedHashSet<>();
            for (int i = 0; i < alternateTitles.getLength(); i++) {
                values.addAll(textContents((Element) alternateTitles.item(i), REUSABLE_NS, "String"));
            }
            return List.copyOf(values);
        } catch (Exception e) {
            logger.warn("Failed to parse XML to extract alternate titles", e);
            return List.of();
        }
    }

    static Optional<String> description(String xml, String preferredLanguage) {
        if (xml == null || xml.isBlank()) {
            return Optional.empty();
        }
        try {
            NodeList citations = parse(xml).getElementsByTagNameNS(REUSABLE_NS, "Citation");
            if (citations.getLength() == 0) {
                return Optional.empty();
            }
            NodeList descriptions = ((Element) citations.item(0)).getElementsByTagNameNS(DUBLIN_CORE_NS, "description");
            String first = null;
            for (int i = 0; i < descriptions.getLength(); i++) {
                Element description = (Element) descriptions.item(i);
                String value = description.getTextContent();
                if (value == null || value.isBlank()) {
                    continue;
                }
                if (preferredLanguage.equals(description.getAttributeNS(XML_NS, "lang"))) {
                    return Optional.of(value);
                }
                if (first == null) {
                    first = value;
                }
            }
            return Optional.ofNullable(first);
        } catch (Exception e) {
            logger.warn("Failed to parse XML to extract the description", e);
            return Optional.empty();
        }
    }

    /**
     * Les items désignés par les éléments de référence {@code r:<referenceLocalName>} d'un fragment
     * DDI 3.3 (par exemple les {@code r:PhysicalInstanceReference} d'une StudyUnit), prêts pour un
     * {@code item/_getList}. Les doublons sont écartés, ainsi que les références incomplètes ou dont
     * la version n'est pas un entier : Colectica ne saurait rien en faire. Liste vide quand le XML
     * est absent ou illisible.
     */
    static List<GetDescriptionsRequest.IdentifierRef> referencedIdentifiers(String xml, String referenceLocalName) {
        if (xml == null || xml.isBlank()) {
            return List.of();
        }
        try {
            NodeList references = parse(xml).getElementsByTagNameNS(REUSABLE_NS, referenceLocalName);
            List<GetDescriptionsRequest.IdentifierRef> identifiers = new ArrayList<>();
            for (int i = 0; i < references.getLength(); i++) {
                Element reference = (Element) references.item(i);
                Optional<GetDescriptionsRequest.IdentifierRef> identifier = identifierOf(reference);
                if (identifier.isEmpty()) {
                    logger.warn(
                            "Ignoring unusable {}: agency={}, id={}, version={}",
                            referenceLocalName,
                            textContent(reference, REUSABLE_NS, "Agency"),
                            textContent(reference, REUSABLE_NS, "ID"),
                            textContent(reference, REUSABLE_NS, "Version"));
                    continue;
                }
                identifiers.add(identifier.get());
            }
            return identifiers.stream().distinct().toList();
        } catch (Exception e) {
            logger.warn("Failed to parse XML to extract {} identifiers", referenceLocalName, e);
            return List.of();
        }
    }

    /**
     * Le même XML sans les {@code r:<referenceLocalName>} dont l'item désigné (agence, identifiant,
     * version) n'est pas dans {@code kept}. Rendu tel quel s'il n'y a rien à retirer ou s'il est
     * illisible.
     */
    static String retainReferences(
            String xml, String referenceLocalName, Set<GetDescriptionsRequest.IdentifierRef> kept) {
        try {
            Document document = parse(xml);
            NodeList references = document.getElementsByTagNameNS(REUSABLE_NS, referenceLocalName);
            List<Node> dropped = new ArrayList<>();
            for (int i = 0; i < references.getLength(); i++) {
                Element reference = (Element) references.item(i);
                if (identifierOf(reference).filter(kept::contains).isEmpty()) {
                    dropped.add(reference);
                }
            }
            if (dropped.isEmpty()) {
                return xml;
            }
            dropped.forEach(reference -> reference.getParentNode().removeChild(reference));
            return toXmlString(document);
        } catch (Exception e) {
            logger.warn("Failed to remove {} from XML, returning it unchanged", referenceLocalName, e);
            return xml;
        }
    }

    /**
     * L'attribut {@code versionDate} de l'item porté par un {@code <Fragment>} DDI 3.3 (premier élément
     * enfant), {@code null} s'il est absent, vide ou si le XML est illisible.
     */
    static String itemVersionDate(String fragmentXml) {
        if (fragmentXml == null || fragmentXml.isBlank()) {
            return null;
        }
        try {
            for (Node child = parse(fragmentXml).getDocumentElement().getFirstChild();
                    child != null;
                    child = child.getNextSibling()) {
                if (child instanceof Element item) {
                    return trimmed(item.getAttribute("versionDate"));
                }
            }
            return null;
        } catch (Exception e) {
            logger.warn("Failed to parse XML to read the item versionDate", e);
            return null;
        }
    }

    /** L'item désigné par une référence (agence, identifiant, version numérique), vide si incomplète. */
    private static Optional<GetDescriptionsRequest.IdentifierRef> identifierOf(Element reference) {
        String agency = trimmed(textContent(reference, REUSABLE_NS, "Agency"));
        String id = trimmed(textContent(reference, REUSABLE_NS, "ID"));
        String version = trimmed(textContent(reference, REUSABLE_NS, "Version"));
        if (agency == null || id == null || version == null || !version.matches("\\d+")) {
            return Optional.empty();
        }
        return Optional.of(new GetDescriptionsRequest.IdentifierRef(agency, id, Integer.parseInt(version)));
    }

    private static String trimmed(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    /**
     * Retire les caractères invisibles ou de contrôle précédant le premier {@code <}. Colectica en
     * émet parfois (BOM notamment) en tête de ses réponses {@code ddiset}, ce qui ferait échouer le parse.
     */
    static String stripLeadingGarbage(String xml) {
        int startIndex = 0;
        while (startIndex < xml.length() && xml.charAt(startIndex) != '<') {
            char c = xml.charAt(startIndex);
            if (!(c == '\uFEFF' || Character.isWhitespace(c) || Character.isISOControl(c) || !Character.isDefined(c))) {
                logger.warn("Unexpected character at position {}: {} (code: {})", startIndex, c, (int) c);
            }
            startIndex++;
        }
        if (startIndex > 0) {
            logger.info("Removed {} leading characters from XML", startIndex);
        }
        return xml.substring(startIndex).trim();
    }

    /**
     * Emballe des documents {@code <Fragment>} DDI 3.3 (tels que renvoyés par Colectica) dans un unique
     * {@code <FragmentInstance>}. Chaque fragment déclare déjà ses namespaces : les déclarations XML de
     * tête sont retirées avant concaténation.
     */
    static String assembleFragmentInstance(List<String> fragmentXmls) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n");
        sb.append("<ddi:FragmentInstance xmlns:ddi=\"ddi:instance:3_3\" xmlns:r=\"ddi:reusable:3_3\">\n");
        for (String fragmentXml : fragmentXmls) {
            sb.append(stripXmlDeclaration(fragmentXml)).append("\n");
        }
        sb.append("</ddi:FragmentInstance>");
        return sb.toString();
    }

    static String stripXmlDeclaration(String xml) {
        String trimmed = xml.stripLeading();
        if (trimmed.startsWith("<?xml")) {
            int end = trimmed.indexOf("?>");
            if (end >= 0) {
                return trimmed.substring(end + 2).stripLeading();
            }
        }
        return trimmed;
    }
}
