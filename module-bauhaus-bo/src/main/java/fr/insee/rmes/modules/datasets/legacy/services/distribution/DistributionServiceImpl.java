package fr.insee.rmes.modules.datasets.legacy.services.distribution;

import static fr.insee.rmes.exceptions.ErrorCodes.DISTRIUBTION_PATCH_INCORRECT_BODY;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.ErrorCodes;
import fr.insee.rmes.exceptions.RmesBadRequestException;
import fr.insee.rmes.exceptions.RmesNotFoundException;
import fr.insee.rmes.graphdb.ontologies.INSEE;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfService;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.datasets.distributions.model.Distribution;
import fr.insee.rmes.modules.datasets.distributions.model.DistributionsForSearch;
import fr.insee.rmes.modules.datasets.distributions.model.PartialDistribution;
import fr.insee.rmes.modules.datasets.distributions.model.PatchDistribution;
import fr.insee.rmes.modules.datasets.legacy.queries.DatasetDistributionQueries;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import fr.insee.rmes.modules.shared_kernel.infrastructure.publication.ObjectPublished;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.DateUtils;
import fr.insee.rmes.utils.Deserializer;
import fr.insee.rmes.utils.DiacriticSorter;
import fr.insee.rmes.utils.IdGenerator;
import java.util.List;
import java.util.Set;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.vocabulary.DCAT;
import org.eclipse.rdf4j.model.vocabulary.DCTERMS;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

@Service
public class DistributionServiceImpl extends RdfService implements DistributionService {
    private final BauhausLanguagesProperties languages;

    private final String datasetsGraphSuffix;

    private final String datasetsBaseUriSuffix;

    private final String baseGraph;

    private final String baseUriGestion;

    private final String distributionsBaseUriSuffix;

    private final String admsGraphSuffix;

    private final DatasetDistributionQueries datasetDistributionQueries;

    private final ApplicationEventPublisher events;

    public DistributionServiceImpl(
            RepositoryGestion repoGestion,
            IdGenerator idGenerator,
            RepositoryPublication repositoryPublication,
            BauhausLanguagesProperties languages,
            ResourcePublisher resourcePublisher,
            @Value("${fr.insee.rmes.bauhaus.datasets.graph}") String datasetsGraphSuffix,
            @Value("${fr.insee.rmes.bauhaus.datasets.baseURI}") String datasetsBaseUriSuffix,
            @Value("${fr.insee.rmes.bauhaus.baseGraph}") String baseGraph,
            @Value("${fr.insee.rmes.bauhaus.sesame.gestion.baseURI}") String baseUriGestion,
            @Value("${fr.insee.rmes.bauhaus.distribution.baseURI}") String distributionsBaseUriSuffix,
            @Value("${fr.insee.rmes.bauhaus.adms.graph}") String admsGraphSuffix,
            DatasetDistributionQueries datasetDistributionQueries,
            ApplicationEventPublisher events) {
        super(repoGestion, idGenerator, repositoryPublication, resourcePublisher);
        this.languages = languages;
        this.datasetsGraphSuffix = datasetsGraphSuffix;
        this.datasetsBaseUriSuffix = datasetsBaseUriSuffix;
        this.baseGraph = baseGraph;
        this.baseUriGestion = baseUriGestion;
        this.distributionsBaseUriSuffix = distributionsBaseUriSuffix;
        this.admsGraphSuffix = admsGraphSuffix;
        this.datasetDistributionQueries = datasetDistributionQueries;
        this.events = events;
    }

    private String getAdmsGraph() {
        return baseGraph + admsGraphSuffix;
    }

    private String getDistributionGraph() {
        return baseGraph + datasetsGraphSuffix;
    }

    private String getDistributionBaseUri() {
        return baseUriGestion + distributionsBaseUriSuffix;
    }

    private String getDatasetsBaseUri() {
        return baseUriGestion + datasetsBaseUriSuffix;
    }

    protected IRI getDatasetIri(String datasetId) {
        return RdfTriples.iriAsIs(getDatasetsBaseUri() + "/" + datasetId);
    }

    protected IRI getDistributionIri(String distributionId) {
        return RdfTriples.iriAsIs(getDistributionBaseUri() + "/" + distributionId);
    }

    @Override
    public List<PartialDistribution> getDistributions() throws RmesException {
        var distributions = this.repoGestion.getResponseAsArray(
                datasetDistributionQueries.getDistributions(getDistributionGraph()));
        return DiacriticSorter.sort(distributions, PartialDistribution[].class, PartialDistribution::labelLg1);
    }

    @Override
    public List<DistributionsForSearch> getDistributionsForSearch() throws RmesException {
        var distributions = this.repoGestion.getResponseAsArray(
                datasetDistributionQueries.getDistributionsForSearch(getDistributionGraph(), getAdmsGraph()));
        return DiacriticSorter.sort(distributions, DistributionsForSearch[].class, DistributionsForSearch::labelLg1);
    }

    @Override
    public Distribution getDistributionByID(String id) throws RmesException {
        JSONObject distributionRaw =
                repoGestion.getResponseAsObject(datasetDistributionQueries.getDistribution(id, getDistributionGraph()));

        if (distributionRaw.isEmpty()) {
            throw new RmesNotFoundException("This distribution does not exist");
        }

        return Deserializer.deserializeJsonString(distributionRaw.toString(), Distribution.class);
    }

    @Override
    public String create(String body) throws RmesException {
        return this.create(Deserializer.deserializeJsonString(body, Distribution.class));
    }

    @Override
    public String create(Distribution distribution) throws RmesException {
        distribution.setId(idGenerator.generateNextId());
        distribution.setValidationState(ValidationStatus.UNPUBLISHED.toString());
        this.validate(distribution);

        distribution.setCreated(DateUtils.getCurrentDate());
        distribution.setUpdated(distribution.getCreated());

        return this.persist(distribution, true);
    }

    @Override
    public String update(String id, String body) throws RmesException {
        return this.update(id, Deserializer.deserializeJsonString(body, Distribution.class));
    }

    @Override
    public String update(String id, Distribution distribution) throws RmesException {
        distribution.setId(id);
        distribution.setValidationState(ValidationStatus.MODIFIED.toString());

        this.validate(distribution);

        distribution.setUpdated(DateUtils.getCurrentDate());

        return this.persist(distribution, false);
    }

    private void savePatched(String distributionId, Distribution distribution) throws RmesException {
        distribution.setId(distributionId);

        this.persist(distribution, false);
    }

    @Override
    public String publishDistribution(String id) throws RmesException {
        ResourcePublisher.rejectIfAlreadyPublished(
                "Distribution", id, getDistributionByID(id).getValidationState());

        IRI iri = getDistributionIri(id);

        Resource graph = RdfTriples.iriAsIs(getDistributionGraph());
        resourcePublisher.publishResource(iri, Set.of(), graph);
        events.publishEvent(new ObjectPublished(iri, graph));

        return id;
    }

    @Override
    public void deleteDistributionId(String distributionId) throws RmesException {
        Distribution distribution = getDistributionByID(distributionId);
        if (isPublished(distribution)) {
            throw new RmesBadRequestException(
                    ErrorCodes.DISTRIBUTION_DELETE_ONLY_UNPUBLISHED, "Only unpublished distributions can be deleted");
        }
        IRI distributionIRI = RdfTriples.iriAsIs(getDistributionBaseUri());
        Resource graph = getDatasetIri(distributionId);
        IRI distributionURI = getDistributionIri(distributionId);
        repoGestion.deleteObject(distributionURI);
        repoGestion.deleteTripletByPredicate(distributionIRI, DCAT.DISTRIBUTION, graph);
    }

    private boolean isPublished(Distribution distribution) {
        return !"Unpublished".equalsIgnoreCase(distribution.getValidationState());
    }

    private String persist(Distribution distribution, boolean creation) throws RmesException {
        Resource graph = RdfTriples.iriAsIs(getDistributionGraph());

        IRI distributionIRI = getDistributionIri(distribution.getId());

        Model model = new LinkedHashModel();

        if (!creation) {
            JSONObject previousValue = new JSONObject(this.getDistributionByID(distribution.getId()));
            if (previousValue.has("idDataset")) {
                IRI iriDataset = getDatasetIri(previousValue.getString("idDataset"));
                repoGestion.deleteTripletByPredicateAndValue(
                        iriDataset, DCAT.HAS_DISTRIBUTION, graph, null, distributionIRI);
            }
        }

        RdfTriples.addUri(
                getDatasetIri(distribution.getIdDataset()), DCAT.HAS_DISTRIBUTION, distributionIRI, model, graph);

        model.add(distributionIRI, INSEE.VALIDATION_STATE, RdfTriples.string(distribution.getValidationState()), graph);
        model.add(distributionIRI, DCTERMS.IDENTIFIER, RdfTriples.string(distribution.getId()), graph);
        model.add(distributionIRI, RDF.TYPE, DCAT.DISTRIBUTION, graph);
        model.add(
                distributionIRI, DCTERMS.TITLE, RdfTriples.string(distribution.getLabelLg1(), languages.lg1()), graph);
        model.add(
                distributionIRI, DCTERMS.TITLE, RdfTriples.string(distribution.getLabelLg2(), languages.lg2()), graph);

        RdfTriples.addString(
                distributionIRI, DCTERMS.DESCRIPTION, distribution.getDescriptionLg1(), languages.lg1(), model, graph);
        RdfTriples.addString(
                distributionIRI, DCTERMS.DESCRIPTION, distribution.getDescriptionLg2(), languages.lg2(), model, graph);
        RdfTriples.addString(distributionIRI, DCTERMS.LANGUAGE, distribution.getLanguage(), model, graph);

        RdfTriples.addDateTime(distributionIRI, DCTERMS.CREATED, distribution.getCreated(), model, graph);
        RdfTriples.addDateTime(distributionIRI, DCTERMS.MODIFIED, distribution.getUpdated(), model, graph);

        RdfTriples.addString(distributionIRI, DCTERMS.FORMAT, distribution.getFormat(), model, graph);
        RdfTriples.addString(distributionIRI, DCAT.MEDIA_TYPE, distribution.getMediaType(), model, graph);
        RdfTriples.addString(distributionIRI, DCAT.COMPRESS_FORMAT, distribution.getCompressFormat(), model, graph);

        RdfTriples.addString(distributionIRI, DCAT.BYTE_SIZE, distribution.getByteSize(), model, graph);

        RdfTriples.addString(distributionIRI, DCAT.ACCESS_URL, distribution.getAccessUrl(), model, graph);
        RdfTriples.addString(distributionIRI, DCAT.DOWNLOAD_URL, distribution.getUrl(), model, graph);

        repoGestion.loadSimpleObject(distributionIRI, model, null);

        return distribution.getId();
    }

    private void validate(Distribution distribution) throws RmesException {
        if (distribution.getIdDataset() == null) {
            throw new RmesBadRequestException("The property idDataset is required");
        }
        if (distribution.getLabelLg1() == null) {
            throw new RmesBadRequestException("The property labelLg1 is required");
        }
        if (distribution.getLabelLg2() == null) {
            throw new RmesBadRequestException("The property labelLg2 is required");
        }
    }

    @Override
    public void patchDistribution(String distributionId, PatchDistribution patchDistribution) throws RmesException {
        Distribution distribution = getDistributionByID(distributionId);
        if (patchDistribution.getUpdated() == null
                && patchDistribution.getByteSize() == null
                && patchDistribution.getUrl() == null) {
            throw new RmesBadRequestException(
                    DISTRIUBTION_PATCH_INCORRECT_BODY,
                    "One of these attributes is required : updated, byteSize or url");
        }
        if (patchDistribution.getUpdated() != null) {
            distribution.setUpdated(patchDistribution.getUpdated());
        }
        if (patchDistribution.getByteSize() != null) {
            distribution.setByteSize(patchDistribution.getByteSize());
        }
        if (patchDistribution.getUrl() != null) {
            distribution.setUrl(patchDistribution.getUrl());
        }
        savePatched(distributionId, distribution);
    }
}
