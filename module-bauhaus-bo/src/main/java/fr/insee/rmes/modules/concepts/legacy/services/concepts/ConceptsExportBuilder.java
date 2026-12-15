package fr.insee.rmes.modules.concepts.legacy.services.concepts;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.json.JSONUtils;
import fr.insee.rmes.modules.commons.domain.model.DisseminationStatus;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfService;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.concepts.legacy.model.ConceptForExport;
import fr.insee.rmes.modules.concepts.legacy.queries.ConceptConceptsQueries;
import fr.insee.rmes.modules.organisations.domain.model.OrganisationOption;
import fr.insee.rmes.modules.organisations.domain.port.clientside.OrganisationService;
import fr.insee.rmes.modules.organisations.legacy.services.OrganisationLabelResolver;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.*;
import fr.insee.rmes.utils.IdGenerator;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Map;
import org.apache.http.HttpStatus;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

@Component
public class ConceptsExportBuilder extends RdfService {

    private static final String CONCEPT_VERSION = "conceptVersion";

    private final LegacyConceptsRepository legacyConceptsRepository;
    private final OrganisationService organisationService;
    private final ExportResponseBuilder exportResponseBuilder;
    private final ConceptConceptsQueries conceptConceptsQueries;

    private static final String XSL_FILE = "/xslTransformerFiles/rmes2odt.xsl";
    private static final String XML_PATTERN = "/xslTransformerFiles/concept/conceptPatternContent.xml";
    private static final String ZIP = "/xslTransformerFiles/concept/toZipForConcept.zip";

    public ConceptsExportBuilder(
            RepositoryGestion repoGestion,
            IdGenerator idGenerator,
            RepositoryPublication repositoryPublication,
            ResourcePublisher resourcePublisher,
            LegacyConceptsRepository legacyConceptsRepository,
            OrganisationService organisationService,
            ExportResponseBuilder exportResponseBuilder,
            ConceptConceptsQueries conceptConceptsQueries) {
        super(repoGestion, idGenerator, repositoryPublication, resourcePublisher);
        this.legacyConceptsRepository = legacyConceptsRepository;
        this.organisationService = organisationService;
        this.exportResponseBuilder = exportResponseBuilder;
        this.conceptConceptsQueries = conceptConceptsQueries;
    }

    private void transformAltLabelListInString(JSONObject general) {
        if (general.has(Constants.ALT_LABEL_LG1)) {
            general.put(
                    Constants.ALT_LABEL_LG1,
                    JSONUtils.jsonArrayOfStringToString(general.getJSONArray(Constants.ALT_LABEL_LG1)));
        } else {
            general.remove(Constants.ALT_LABEL_LG1);
        }
        if (general.has(Constants.ALT_LABEL_LG2)) {
            general.put(
                    Constants.ALT_LABEL_LG2,
                    JSONUtils.jsonArrayOfStringToString(general.getJSONArray(Constants.ALT_LABEL_LG2)));
        } else {
            general.remove(Constants.ALT_LABEL_LG2);
        }
    }

    public ConceptForExport getConceptData(String id) throws RmesException {
        ConceptForExport concept;
        JSONObject general = legacyConceptsRepository.getConceptById(id);
        transformAltLabelListInString(general);

        JSONArray links = repoGestion.getResponseAsArray(conceptConceptsQueries.conceptLinks(id));
        JSONObject notes = repoGestion.getResponseAsObject(
                conceptConceptsQueries.conceptNotesQuery(id, Integer.parseInt(general.getString(CONCEPT_VERSION))));

        // Deserialization in the `ConceptForExport` class
        ObjectMapper mapper = new ObjectMapper();
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(DeserializationFeature.ACCEPT_SINGLE_VALUE_AS_ARRAY, true);
        try {
            concept = mapper.readValue(general.toString(), ConceptForExport.class);
            concept.addLinks(links);
            concept.addNotes(notes);

            // format specific data
            concept.setIsValidated(ExportResponseBuilder.toValidationStatus(concept.getIsValidated(), false));
            concept.setDisseminationStatus(DisseminationStatus.getEnumLabel(concept.getDisseminationStatus()));
            concept.setCreated(DateUtils.toDate(concept.getCreated()));
            concept.setModified(DateUtils.toDate(concept.getModified()));
            concept.setValid(DateUtils.toDate(concept.getValid()));

            resolveOrganisationLabels(concept);
        } catch (JsonProcessingException e) {
            throw new RmesException(
                    HttpStatus.SC_INTERNAL_SERVER_ERROR,
                    e.getMessage(),
                    e.getClass().getSimpleName());
        }
        return concept;
    }

    private void resolveOrganisationLabels(ConceptForExport concept) {
        Map<String, OrganisationOption> organisations = OrganisationLabelResolver.organisationsByIdentifier(
                organisationService, Arrays.asList(concept.getCreator(), concept.getContributor()));
        concept.setCreator(OrganisationLabelResolver.labelOrReadableIdentifier(concept.getCreator(), organisations));
        concept.setContributor(
                OrganisationLabelResolver.labelOrReadableIdentifier(concept.getContributor(), organisations));
    }

    public ResponseEntity<Resource> exportAsResponse(
            String fileName, Map<String, String> xmlContent, boolean lg1, boolean lg2, boolean includeEmptyFields)
            throws RmesException {
        String parametersXML = XsltUtils.buildParams(lg1, lg2, includeEmptyFields, Constants.CONCEPT);
        xmlContent.put(Constants.PARAMETERS_FILE, parametersXML);
        return exportResponseBuilder.exportAsODT(fileName, xmlContent, XSL_FILE, XML_PATTERN, ZIP, Constants.CONCEPT);
    }

    public InputStream exportAsInputStream(
            String fileName, Map<String, String> xmlContent, boolean lg1, boolean lg2, boolean includeEmptyFields)
            throws RmesException {
        String parametersXML = XsltUtils.buildParams(lg1, lg2, includeEmptyFields, Constants.CONCEPT);
        xmlContent.put(Constants.PARAMETERS_FILE, parametersXML);
        return exportResponseBuilder.exportAsInputStream(
                fileName, xmlContent, XSL_FILE, XML_PATTERN, ZIP, Constants.CONCEPT, FilesUtils.ODT_EXTENSION);
    }
}
