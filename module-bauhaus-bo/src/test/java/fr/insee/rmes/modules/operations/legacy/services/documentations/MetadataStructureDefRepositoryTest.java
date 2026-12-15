package fr.insee.rmes.modules.operations.legacy.services.documentations;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.operations.msd.infrastructure.graphdb.DocumentationQueries;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MetadataStructureDefRepositoryTest {

    @Mock
    RepositoryGestion repoGestion;

    @Mock
    DocumentationQueries documentationQueries;

    @InjectMocks
    MetadataStructureDefRepository metadataStructureDefRepository;

    JSONObject correctJsonObject =
            new JSONObject().put(Constants.ID, "Constants.ID").put(Constants.URI, "Constants.URI");
    JSONObject falseJsonObject = new JSONObject().put(Constants.ID, "Constants.ID");
    JSONArray array = new JSONArray().put(correctJsonObject).put(falseJsonObject);

    @Test
    void shouldThrowARmesExceptionWhenTransformRangeType() {
        JSONObject mas = new JSONObject().put("keyExample", "valueExample");
        RmesException exception =
                assertThrows(RmesException.class, () -> metadataStructureDefRepository.transformRangeType(mas));
        assertTrue(exception.getDetails().contains("At least one attribute don't have range"));
    }

    @Test
    void shouldThrowAnIllegalArgumentExceptionWhenTransformRangeType() {
        JSONObject mas = new JSONObject().put("range", "rangeValue");
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class, () -> metadataStructureDefRepository.transformRangeType(mas));
        assertTrue(exception.getMessage().contains("Not a valid (absolute) IRI:"));
    }

    @Test
    void shouldTransformRangeType() throws RmesException {
        JSONObject jsonObjectBefore =
                new JSONObject().put("range", "urn:example:example").put(Constants.CODELIST, "value");
        metadataStructureDefRepository.transformRangeType(jsonObjectBefore);
        boolean isRangeKeyRemoved = !jsonObjectBefore.has("range");
        boolean isConstantsCodeListKeyRemoved = !jsonObjectBefore.has(Constants.CODELIST);
        boolean isConstantsRangeTypeKeyAdded = jsonObjectBefore.has(Constants.RANGE_TYPE);
        Assertions.assertTrue(isRangeKeyRemoved && isConstantsCodeListKeyRemoved && isConstantsRangeTypeKeyAdded);
    }

    @Test
    void shouldGetMetadataAttributesUriWhenAttributesEmpty() throws RmesException {
        when(documentationQueries.getAttributesUriQuery()).thenReturn("mock-attributes-query");
        when(repoGestion.getResponseAsArray("mock-attributes-query")).thenReturn(new JSONArray());
        Map<String, String> actual = metadataStructureDefRepository.getMetadataAttributesUri();
        assertEquals(new HashMap<>(), actual);
    }

    @Test
    void shouldGetMetadataAttributesUriWhenAttributesNotEmpty() throws RmesException {
        when(documentationQueries.getAttributesUriQuery()).thenReturn("mock-attributes-query");
        when(repoGestion.getResponseAsArray("mock-attributes-query")).thenReturn(array);
        Map<String, String> actual = metadataStructureDefRepository.getMetadataAttributesUri();
        assertEquals("{CONSTANTS.ID=Constants.URI}", actual.toString());
    }
}
