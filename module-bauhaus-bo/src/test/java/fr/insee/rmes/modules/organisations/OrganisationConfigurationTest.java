package fr.insee.rmes.modules.organisations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import fr.insee.rmes.modules.organisations.domain.port.serverside.OrganisationRepository;
import fr.insee.rmes.modules.organisations.domain.port.serverside.OrganisationsRepository;
import fr.insee.rmes.modules.organisations.infrastructure.graphdb.GraphDBOrganisationsRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class OrganisationConfigurationTest {

    private final GraphDBOrganisationsRepository graphDbRepository = mock(GraphDBOrganisationsRepository.class);

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(OrganisationConfiguration.class)
            .withBean(GraphDBOrganisationsRepository.class, () -> graphDbRepository)
            .withBean(OrganisationRepository.class, () -> mock(OrganisationRepository.class));

    @Test
    void the_injected_organisations_repository_memoizes_the_identifier_lookups() {
        contextRunner.run(context -> {
            when(graphDbRepository.getAdmsIdentifier("DG75-F601")).thenReturn(Optional.of("HIE3000165"));
            OrganisationsRepository repository = context.getBean(OrganisationsRepository.class);

            repository.getAdmsIdentifier("DG75-F601");
            assertThat(repository.getAdmsIdentifier("DG75-F601")).contains("HIE3000165");

            verify(graphDbRepository, times(1)).getAdmsIdentifier("DG75-F601");
        });
    }
}
