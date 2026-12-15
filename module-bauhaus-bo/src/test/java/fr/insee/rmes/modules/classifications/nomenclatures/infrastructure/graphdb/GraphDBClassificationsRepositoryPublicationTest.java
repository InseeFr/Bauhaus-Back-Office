package fr.insee.rmes.modules.classifications.nomenclatures.infrastructure.graphdb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.config.BauhausIriFactoryStub;
import fr.insee.rmes.config.GraphsPropertiesStub;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassification;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import fr.insee.rmes.modules.shared_kernel.infrastructure.publication.ObjectPublished;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class GraphDBClassificationsRepositoryPublicationTest {

    private static final String GRAPH = "http://rdf.insee.fr/graphes/codes/naf2025";
    private static final String URI = "http://rdf.insee.fr/codes/naf2025/naf";

    @Mock
    RepositoryGestion repositoryGestion;

    @Mock
    ClassificationPublisher classificationPublisher;

    @Mock
    ApplicationEventPublisher events;

    private final ClassificationsQueries queries =
            new ClassificationsQueries(new BauhausLanguagesProperties("fr", "en"), GraphsPropertiesStub.stub());

    private GraphDBClassificationsRepository repository;

    @BeforeEach
    void setUp() {
        repository = new GraphDBClassificationsRepository(
                repositoryGestion,
                null,
                null,
                new BauhausLanguagesProperties("fr", "en"),
                null,
                null,
                queries,
                GraphsPropertiesStub.stub(),
                BauhausIriFactoryStub.stub(""),
                classificationPublisher,
                events);
    }

    @Test
    void publishing_copies_the_graph_then_announces_the_publication_in_the_nomenclatures_graph() throws RmesException {
        when(repositoryGestion.getResponseAsObject(queries.getGraphUriById("naf2025")))
                .thenReturn(new JSONObject().put("graph", GRAPH).put("uri", URI));

        repository.publish("naf2025");

        verify(classificationPublisher).publishClassification(RdfTriples.iriAsIs(GRAPH));
        verify(events)
                .publishEvent(new ObjectPublished(
                        RdfTriples.iri(URI),
                        RdfTriples.iriAsIs(GraphsPropertiesStub.stub().classifFamiliesGraph())));
    }

    @Test
    void an_unknown_classification_does_not_exist() throws RmesException {
        when(repositoryGestion.getResponseAsObject(queries.getGraphUriById("naf2025")))
                .thenReturn(new JSONObject());

        assertThat(repository.exists("naf2025")).isFalse();
    }

    @Test
    void the_validation_status_is_read_from_the_classification() throws RmesException {
        when(repositoryGestion.getResponseAsObject(queries.classificationQuery("naf2025")))
                .thenReturn(new JSONObject().put("validationState", "Validated"));

        assertThat(repository.getValidationStatus("naf2025")).isEqualTo(ValidationStatus.VALIDATED);
    }

    @Test
    void classifications_are_sorted_by_label_with_their_alt_labels_merged() throws RmesException {
        when(repositoryGestion.getResponseAsArray(queries.classificationsQuery()))
                .thenReturn(new JSONArray()
                        .put(new JSONObject()
                                .put("id", "1")
                                .put("label", "value 1")
                                .put("altLabels", "label"))
                        .put(new JSONObject()
                                .put("id", "1")
                                .put("label", "value 1")
                                .put("altLabels", "value 2"))
                        .put(new JSONObject()
                                .put("id", "3")
                                .put("label", "alabel 1")
                                .put("altLabels", "label")));

        assertThat(repository.getClassifications())
                .containsExactly(
                        new PartialClassification("3", "alabel 1", "label"),
                        new PartialClassification("1", "value 1", "label || value 2"));
    }
}
