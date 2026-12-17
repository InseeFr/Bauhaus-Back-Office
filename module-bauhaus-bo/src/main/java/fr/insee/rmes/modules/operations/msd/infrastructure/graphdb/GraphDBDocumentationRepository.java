package fr.insee.rmes.modules.operations.msd.infrastructure.graphdb;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.json.JSONUtils;
import fr.insee.rmes.modules.commons.domain.GenericInternalServerException;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.operations.documents.domain.port.serverside.DocumentFileStorage;
import fr.insee.rmes.modules.operations.legacy.model.documentations.RangeType;
import fr.insee.rmes.modules.operations.msd.domain.NotFoundAttributeException;
import fr.insee.rmes.modules.operations.msd.domain.OperationDocumentationRubricWithoutRangeException;
import fr.insee.rmes.modules.operations.msd.domain.model.DocumentationAttribute;
import fr.insee.rmes.modules.operations.msd.domain.model.MetadataReportVolume;
import fr.insee.rmes.modules.operations.msd.domain.port.serverside.DocumentationRepository;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.stream.Collectors;
import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.stereotype.Repository;

@Repository
public class GraphDBDocumentationRepository implements DocumentationRepository {

    private static final String RANGE = "range";

    private final RepositoryGestion repositoryGestion;
    private final DocumentationQueries documentationQueries;
    private final BauhausLanguagesProperties languages;
    private final DocumentFileStorage documentFileStorage;

    public GraphDBDocumentationRepository(
            RepositoryGestion repositoryGestion,
            DocumentationQueries documentationQueries,
            BauhausLanguagesProperties languages,
            DocumentFileStorage documentFileStorage) {
        this.repositoryGestion = repositoryGestion;
        this.documentationQueries = documentationQueries;
        this.languages = languages;
        this.documentFileStorage = documentFileStorage;
    }

    @Override
    public List<DocumentationAttribute> getAttributesSpecification()
            throws GenericInternalServerException, OperationDocumentationRubricWithoutRangeException {
        JSONArray attributesList;
        try {
            attributesList = repositoryGestion.getResponseAsArray(documentationQueries.getAttributesQuery());
        } catch (RmesException e) {
            throw new GenericInternalServerException(e.getDetails());
        }

        List<DocumentationAttribute> documentationAttributes = new ArrayList<>();

        if (!attributesList.isEmpty()) {
            for (int i = 0; i < attributesList.length(); i++) {
                JSONObject attribute = attributesList.getJSONObject(i);
                transformRangeType(attribute);
                documentationAttributes.add(DocumentationAttributeJsonMapper.fromJson(attribute));
            }
        }
        return documentationAttributes;
    }

    @Override
    public DocumentationAttribute getAttributeSpecification(String id)
            throws GenericInternalServerException, OperationDocumentationRubricWithoutRangeException,
                    NotFoundAttributeException {
        JSONObject mas;
        try {
            mas = repositoryGestion.getResponseAsObject(documentationQueries.getAttributeSpecificationQuery(id));
        } catch (RmesException e) {
            throw new GenericInternalServerException(e.getDetails());
        }
        if (mas.isEmpty()) {
            throw new NotFoundAttributeException(id);
        }
        transformRangeType(mas);
        mas.put(Constants.ID, id);
        return DocumentationAttributeJsonMapper.fromJson(mas);
    }

    private void transformRangeType(JSONObject mas) throws OperationDocumentationRubricWithoutRangeException {
        if (!mas.has(RANGE)) {
            throw new OperationDocumentationRubricWithoutRangeException(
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

    @Override
    public MetadataReportVolume getVolume(String idSims) throws GenericInternalServerException {
        try {
            Map<String, Long> textByLanguage = JSONUtils.stream(repositoryGestion.getResponseAsArray(
                            documentationQueries.getMetadataReportTextVolume(idSims)))
                    .collect(Collectors.toMap(row -> row.getString("language"), row -> row.optLong("length")));
            List<OptionalLong> documentSizes = JSONUtils.stream(repositoryGestion.getResponseAsArray(
                            documentationQueries.getMetadataReportDocumentSizes(idSims)))
                    .map(row -> row.has("size")
                            ? OptionalLong.of(row.getLong("size"))
                            : documentFileStorage.size(documentFileStorage.fileNameOf(row.getString("url"))))
                    .toList();
            return new MetadataReportVolume(
                    textByLanguage.getOrDefault(languages.lg1(), 0L),
                    textByLanguage.getOrDefault(languages.lg2(), 0L),
                    documentSizes);
        } catch (RmesException e) {
            throw new GenericInternalServerException(e.getDetails());
        }
    }
}
