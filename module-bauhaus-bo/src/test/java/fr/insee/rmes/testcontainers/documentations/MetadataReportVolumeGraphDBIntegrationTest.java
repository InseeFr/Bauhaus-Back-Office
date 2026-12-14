package fr.insee.rmes.testcontainers.documentations;

import static org.assertj.core.api.Assertions.assertThat;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.config.GraphsPropertiesStub;
import fr.insee.rmes.graphdb.RepositoryInitiator;
import fr.insee.rmes.graphdb.RepositoryUtils;
import fr.insee.rmes.modules.operations.documents.domain.InMemoryDocumentFileStorage;
import fr.insee.rmes.modules.operations.msd.domain.model.MetadataReportVolume;
import fr.insee.rmes.modules.operations.msd.infrastructure.graphdb.DocumentationQueries;
import fr.insee.rmes.modules.operations.msd.infrastructure.graphdb.GraphDBDocumentationRepository;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.testcontainers.WithGraphDBContainer;
import java.util.OptionalLong;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("integration")
class MetadataReportVolumeGraphDBIntegrationTest extends WithGraphDBContainer {

    private final RepositoryGestion repositoryGestion = new RepositoryGestion(
            getRdfGestionConnectionDetails(), new RepositoryUtils(null, RepositoryInitiator.Type.DISABLED));

    private final BauhausLanguagesProperties languages = new BauhausLanguagesProperties("fr", "en");

    private final InMemoryDocumentFileStorage storage = new InMemoryDocumentFileStorage();

    private final GraphDBDocumentationRepository repository = new GraphDBDocumentationRepository(
            repositoryGestion, new DocumentationQueries(languages, GraphsPropertiesStub.stub()), languages, storage);

    @BeforeAll
    static void initData() {
        fixtureLoader().withTrigFiles("sims-export-size-it.trig");
    }

    @Test
    void measures_the_rich_text_of_each_language_and_the_stored_documents() throws Exception {
        MetadataReportVolume volume = repository.getVolume("9901");

        assertThat(volume.textLg1()).isEqualTo("<p>Bonjour</p>".length() + "<p>Au revoir</p>".length());
        assertThat(volume.textLg2()).isEqualTo("<p>Hello</p>".length());
        assertThat(volume.documentSizes()).containsExactlyInAnyOrder(OptionalLong.of(1_500_000), OptionalLong.empty());
    }

    @Test
    void reads_the_size_of_a_document_without_extent_from_the_storage() throws Exception {
        storage.put("annexe-9901.pdf", "contenu");

        MetadataReportVolume volume = repository.getVolume("9901");

        assertThat(volume.documentSizes()).containsExactlyInAnyOrder(OptionalLong.of(1_500_000), OptionalLong.of(7));
    }
}
