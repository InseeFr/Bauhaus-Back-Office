package fr.insee.rmes.modules.operations.legacy.services.documentations;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.json.JSONUtils;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfService;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.operations.legacy.model.documentations.RangeType;
import fr.insee.rmes.modules.operations.msd.infrastructure.graphdb.DocumentationQueries;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.IdGenerator;
import java.util.HashMap;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.apache.http.HttpStatus;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class MetadataStructureDefRepository extends RdfService {

    private static final String RANGE = "range";
    static final Logger logger = LoggerFactory.getLogger(MetadataStructureDefRepository.class);

    private final DocumentationQueries documentationQueries;

    public MetadataStructureDefRepository(
            RepositoryGestion repoGestion,
            IdGenerator idGenerator,
            RepositoryPublication repositoryPublication,
            ResourcePublisher resourcePublisher,
            DocumentationQueries documentationQueries) {
        super(repoGestion, idGenerator, repositoryPublication, resourcePublisher);
        this.documentationQueries = documentationQueries;
    }

    public void transformRangeType(JSONObject mas) throws RmesException {
        if (!mas.has(RANGE)) {
            throw new RmesException(
                    HttpStatus.SC_INTERNAL_SERVER_ERROR,
                    "At least one attribute don't have range",
                    (mas.has("id") ? mas.get(Constants.ID) : mas).toString());
        }
        String rangeUri = mas.getString(RANGE);
        RangeType type = RangeType.getEnumByRdfType(RdfTriples.iri(rangeUri));
        mas.put(Constants.RANGE_TYPE, type.getJsonType());
        mas.remove(RANGE);

        if (!type.equals(RangeType.CODELIST)) {
            mas.remove(Constants.CODELIST);
        }
    }

    public Map<String, String> getMetadataAttributesUri() throws RmesException {
        Map<String, String> attributes = new HashMap<>();
        JSONArray attributesList = repoGestion.getResponseAsArray(documentationQueries.getAttributesUriQuery());
        if (!attributesList.isEmpty()) {
            JSONUtils.stream(attributesList).forEach(attribute -> {
                if (attribute.has(Constants.ID) && attribute.has(Constants.URI)) {
                    String id = StringUtils.upperCase(attribute.getString(Constants.ID));
                    attributes.put(id, attribute.getString(Constants.URI));
                }
            });
        }
        return attributes;
    }
}
