package fr.insee.rmes.infrastructure.webservice.datasets;

import static org.mockito.Mockito.doNothing;

import fr.insee.rmes.AppSpringBootTest;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.datasets.distributions.webservice.DistributionResources;
import fr.insee.rmes.modules.datasets.legacy.services.datasets.DatasetService;
import fr.insee.rmes.modules.datasets.legacy.services.distribution.DistributionService;
import fr.insee.rmes.modules.users.domain.port.clientside.UserService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@ExtendWith(MockitoExtension.class)
@AppSpringBootTest
class DistributionResourcesTest {

    @MockitoBean
    DistributionService distributionService;

    @MockitoBean
    DatasetService datasetService;

    @MockitoBean
    UserService userService;

    @Test
    void shouldReturnResponseWhenDeleteDistribution() throws RmesException {
        doNothing().when(distributionService).deleteDistributionId("distribution id mocked");
        DistributionResources distributionResources =
                new DistributionResources(distributionService, datasetService, userService);
        String actual = distributionResources
                .deleteDistribution("distribution id mocked")
                .toString();
        Assertions.assertEquals("<200 OK OK,[]>", actual);
    }
}
