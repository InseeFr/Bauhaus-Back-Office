package fr.insee.rmes.infrastructure.webservice.datasets;

import static org.mockito.Mockito.doNothing;

import fr.insee.rmes.AppSpringBootTest;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.concepts.legacy.services.ConceptsService;
import fr.insee.rmes.modules.datasets.datasets.webservice.DatasetResources;
import fr.insee.rmes.modules.datasets.legacy.services.datasets.DatasetService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@ExtendWith(MockitoExtension.class)
@AppSpringBootTest
class DatasetResourcesTest {

    @MockitoBean
    ConceptsService conceptsService;

    @MockitoBean
    DatasetService datasetService;

    @Test
    void shouldReturnResponseWhenDeleteDataset() throws RmesException {
        doNothing().when(conceptsService).deleteConcept("id mocked");
        DatasetResources datasetResources = new DatasetResources(datasetService);
        String actual = datasetResources.deleteDataset("id mocked").toString();
        Assertions.assertEquals("<200 OK OK,[]>", actual);
    }
}
