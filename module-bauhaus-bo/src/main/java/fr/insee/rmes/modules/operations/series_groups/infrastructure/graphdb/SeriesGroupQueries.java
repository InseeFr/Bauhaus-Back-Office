package fr.insee.rmes.modules.operations.series_groups.infrastructure.graphdb;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.GraphsProperties;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.freemarker.FreeMarkerUtils;
import fr.insee.rmes.graphdb.SparqlLiterals;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.eclipse.rdf4j.model.IRI;
import org.springframework.stereotype.Component;

@Component
public class SeriesGroupQueries {

    private static final String ROOT = "operations/seriesGroups/";
    private static final String OPERATIONS_GRAPH = "OPERATIONS_GRAPH";
    private static final String GROUP = "GROUP";
    private static final String GROUPS = "GROUPS";
    private static final String SERIES = "SERIES";

    private final BauhausLanguagesProperties languages;
    private final GraphsProperties graphs;

    public SeriesGroupQueries(BauhausLanguagesProperties languages, GraphsProperties graphs) {
        this.languages = languages;
        this.graphs = graphs;
    }

    public String getSeriesGroups() throws RmesException {
        return build("getSeriesGroups.ftlh", params());
    }

    public String getSeriesGroup(IRI group) throws RmesException {
        Map<String, Object> params = params();
        params.put(GROUP, SparqlLiterals.iri(group.stringValue()));
        return build("getSeriesGroup.ftlh", params);
    }

    public String getContributors(IRI group) throws RmesException {
        Map<String, Object> params = params();
        params.put(GROUP, SparqlLiterals.iri(group.stringValue()));
        return build("getSeriesGroupContributors.ftlh", params);
    }

    public String getMembers(IRI group, String seriesBaseUri) throws RmesException {
        Map<String, Object> params = params();
        params.put(GROUP, SparqlLiterals.iri(group.stringValue()));
        params.put("SERIES_BASE_URI", SparqlLiterals.literal(seriesBaseUri));
        return build("getSeriesGroupMembers.ftlh", params);
    }

    public String exists(IRI group) throws RmesException {
        Map<String, Object> params = params();
        params.put(GROUP, SparqlLiterals.iri(group.stringValue()));
        return build("checkIfSeriesGroupExists.ftlh", params);
    }

    public String getValidationState(IRI group) throws RmesException {
        Map<String, Object> params = params();
        params.put(GROUP, SparqlLiterals.iri(group.stringValue()));
        return build("getSeriesGroupValidationState.ftlh", params);
    }

    public String getGroupsOfSeries(IRI series) throws RmesException {
        Map<String, Object> params = params();
        params.put(SERIES, SparqlLiterals.iri(series.stringValue()));
        return build("getGroupsOfSeries.ftlh", params);
    }

    public String replaceGroupsOfSeries(IRI series, Collection<IRI> groups) throws RmesException {
        Map<String, Object> params = params();
        params.put(SERIES, SparqlLiterals.iri(series.stringValue()));
        params.put(GROUPS, iris(groups));
        return build("replaceGroupsOfSeries.ftlh", params);
    }

    public String markAsModified(Collection<IRI> groups) throws RmesException {
        Map<String, Object> params = params();
        params.put(GROUPS, iris(groups));
        return build("markSeriesGroupsAsModified.ftlh", params);
    }

    private static List<String> iris(Collection<IRI> values) {
        return values.stream().map(iri -> SparqlLiterals.iri(iri.stringValue())).toList();
    }

    private Map<String, Object> params() {
        Map<String, Object> params = new HashMap<>();
        params.put(OPERATIONS_GRAPH, SparqlLiterals.iri(graphs.operationsGraph()));
        params.put("LG1", SparqlLiterals.literal(languages.lg1()));
        params.put("LG2", SparqlLiterals.literal(languages.lg2()));
        return params;
    }

    private static String build(String fileName, Map<String, Object> params) throws RmesException {
        return FreeMarkerUtils.buildRequest(ROOT, fileName, params);
    }
}
