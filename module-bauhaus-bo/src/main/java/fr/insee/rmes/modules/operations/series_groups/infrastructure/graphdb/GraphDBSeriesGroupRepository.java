package fr.insee.rmes.modules.operations.series_groups.infrastructure.graphdb;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.graphdb.ObjectType;
import fr.insee.rmes.graphdb.ontologies.INSEE;
import fr.insee.rmes.json.JSONUtils;
import fr.insee.rmes.modules.commons.hexagonal.ServerSideAdaptor;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausUriBuilder;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.operations.series_groups.domain.model.PartialSeriesGroup;
import fr.insee.rmes.modules.operations.series_groups.domain.model.SeriesGroup;
import fr.insee.rmes.modules.operations.series_groups.domain.model.SeriesGroupMember;
import fr.insee.rmes.modules.operations.series_groups.domain.port.serverside.SeriesGroupRepository;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import fr.insee.rmes.modules.shared_kernel.infrastructure.publication.ObjectPublished;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.DiacriticSorter;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.vocabulary.DC;
import org.eclipse.rdf4j.model.vocabulary.DCTERMS;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.RDFS;
import org.json.JSONObject;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Repository;

@ServerSideAdaptor
@Repository
public class GraphDBSeriesGroupRepository implements SeriesGroupRepository {

    private final RepositoryGestion repositoryGestion;
    private final SeriesGroupQueries queries;
    private final ResourcePublisher resourcePublisher;
    private final BauhausLanguagesProperties languages;
    private final BauhausIriFactory iriFactory;
    private final BauhausUriBuilder uriBuilder;
    private final ApplicationEventPublisher events;

    public GraphDBSeriesGroupRepository(
            RepositoryGestion repositoryGestion,
            SeriesGroupQueries queries,
            ResourcePublisher resourcePublisher,
            BauhausLanguagesProperties languages,
            BauhausIriFactory iriFactory,
            BauhausUriBuilder uriBuilder,
            ApplicationEventPublisher events) {
        this.repositoryGestion = repositoryGestion;
        this.queries = queries;
        this.resourcePublisher = resourcePublisher;
        this.languages = languages;
        this.iriFactory = iriFactory;
        this.uriBuilder = uriBuilder;
        this.events = events;
    }

    @Override
    public List<PartialSeriesGroup> findAll() throws RmesException {
        return DiacriticSorter.sort(
                repositoryGestion.getResponseAsArray(queries.getSeriesGroups()),
                PartialSeriesGroup[].class,
                PartialSeriesGroup::label);
    }

    @Override
    public Optional<SeriesGroup> findById(String id) throws RmesException {
        IRI groupIri = groupIri(id);
        JSONObject group = repositoryGestion.getResponseAsObject(queries.getSeriesGroup(groupIri));
        if (group.isEmpty()) {
            return Optional.empty();
        }
        List<String> contributors = JSONUtils.stream(
                        repositoryGestion.getResponseAsArray(queries.getContributors(groupIri)))
                .map(row -> row.getString("contributor"))
                .toList();
        List<SeriesGroupMember> series = JSONUtils.stream(repositoryGestion.getResponseAsArray(
                        queries.getMembers(groupIri, uriBuilder.getBaseUriGestion(ObjectType.SERIES) + "/")))
                .filter(row -> !row.isEmpty())
                .map(row -> new SeriesGroupMember(
                        row.optString("id", null), row.optString("labelLg1", null), row.optString("labelLg2", null)))
                .toList();
        return Optional.of(new SeriesGroup(
                group.optString("id", id),
                group.optString("prefLabelLg1", null),
                group.optString("prefLabelLg2", null),
                group.optString("descriptionLg1", null),
                group.optString("descriptionLg2", null),
                group.optString("creator", null),
                contributors,
                group.optString("validationState", null),
                group.optString("created", null),
                group.optString("modified", null),
                series));
    }

    @Override
    public boolean exists(String id) throws RmesException {
        return repositoryGestion.getResponseAsBoolean(queries.exists(groupIri(id)));
    }

    @Override
    public ValidationStatus getValidationStatus(String id) throws RmesException {
        var state = repositoryGestion.getResponseAsObject(queries.getValidationState(groupIri(id)));
        return ValidationStatus.fromValue(state.optString("state", null));
    }

    @Override
    public void save(SeriesGroup group) throws RmesException {
        Model model = new LinkedHashModel();
        IRI groupIri = groupIri(group.id());
        Resource graph = iriFactory.operationsGraph();

        model.add(groupIri, RDF.TYPE, RDF.BAG, graph);
        model.add(groupIri, DCTERMS.IDENTIFIER, RdfTriples.string(group.id()), graph);
        model.add(groupIri, DCTERMS.TITLE, RdfTriples.string(group.prefLabelLg1(), languages.lg1()), graph);
        model.add(groupIri, INSEE.VALIDATION_STATE, RdfTriples.string(group.validationState()), graph);
        RdfTriples.addString(groupIri, DCTERMS.TITLE, group.prefLabelLg2(), languages.lg2(), model, graph);
        RdfTriples.addString(groupIri, DCTERMS.DESCRIPTION, group.descriptionLg1(), languages.lg1(), model, graph);
        RdfTriples.addString(groupIri, DCTERMS.DESCRIPTION, group.descriptionLg2(), languages.lg2(), model, graph);
        RdfTriples.addUri(groupIri, DC.CREATOR, group.creator(), model, graph);
        group.contributors()
                .forEach(contributor -> RdfTriples.addUri(groupIri, DC.CONTRIBUTOR, contributor, model, graph));
        RdfTriples.addDateTime(groupIri, DCTERMS.CREATED, group.created(), model, graph);
        RdfTriples.addDateTime(groupIri, DCTERMS.MODIFIED, group.modified(), model, graph);
        group.series().forEach(series -> model.add(groupIri, RDFS.MEMBER, iriFactory.series(series.id()), graph));

        repositoryGestion.loadSimpleObject(groupIri, model);
    }

    @Override
    public void publish(String id) throws RmesException {
        IRI groupIri = groupIri(id);
        Resource graph = iriFactory.operationsGraph();
        resourcePublisher.publishResource(groupIri, Set.of(Constants.VALIDATION_STATE, Constants.CONTRIBUTOR), graph);
        events.publishEvent(new ObjectPublished(groupIri, graph));
    }

    @Override
    public List<PartialSeriesGroup> findGroupsOfSeries(String seriesId) throws RmesException {
        return DiacriticSorter.sort(
                repositoryGestion.getResponseAsArray(queries.getGroupsOfSeries(iriFactory.series(seriesId))),
                PartialSeriesGroup[].class,
                PartialSeriesGroup::label);
    }

    @Override
    public void replaceGroupsOfSeries(String seriesId, List<String> groupIds) throws RmesException {
        IRI seriesIri = iriFactory.series(seriesId);
        Set<IRI> before = new HashSet<>(
                findGroupsOfSeries(seriesId).stream().map(g -> groupIri(g.id())).toList());
        Set<IRI> after =
                new LinkedHashSet<>(groupIds.stream().map(this::groupIri).toList());

        repositoryGestion.executeUpdate(queries.replaceGroupsOfSeries(seriesIri, after));

        Set<IRI> changed = new HashSet<>(before);
        changed.addAll(after);
        changed.removeIf(iri -> before.contains(iri) && after.contains(iri));
        if (!changed.isEmpty()) {
            repositoryGestion.executeUpdate(queries.markAsModified(changed));
        }
    }

    private IRI groupIri(String id) {
        return iriFactory.objectIri(ObjectType.SERIES_GROUP, id);
    }
}
