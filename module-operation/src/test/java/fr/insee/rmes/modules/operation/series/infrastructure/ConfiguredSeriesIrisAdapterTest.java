package fr.insee.rmes.modules.operation.series.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ConfiguredSeriesIrisAdapterTest {

    private final ConfiguredSeriesIrisAdapter adapter =
            new ConfiguredSeriesIrisAdapter("http://id.insee.fr/", "http://bauhaus/", "operations/serie");

    @Test
    void namesTheSeriesUnderItsPublicationAndItsManagementIri() {
        assertThat(adapter.irisOf("s1001"))
                .containsExactly("http://id.insee.fr/operations/serie/s1001", "http://bauhaus/operations/serie/s1001");
    }
}
