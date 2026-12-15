package fr.insee.rmes.modules.operations.families.infrastructure.graphdb;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.Constants;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.ErrorCodes;
import fr.insee.rmes.exceptions.RmesNotFoundException;
import fr.insee.rmes.graphdb.ObjectType;
import fr.insee.rmes.graphdb.ontologies.ADMS;
import fr.insee.rmes.graphdb.ontologies.INSEE;
import fr.insee.rmes.json.JSONUtils;
import fr.insee.rmes.modules.commons.hexagonal.ServerSideAdaptor;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.operations.families.domain.model.OperationFamily;
import fr.insee.rmes.modules.operations.families.domain.model.OperationFamilySeries;
import fr.insee.rmes.modules.operations.families.domain.model.OperationFamilySeriesWithReport;
import fr.insee.rmes.modules.operations.families.domain.model.OperationFamilySubject;
import fr.insee.rmes.modules.operations.families.domain.model.PartialOperationFamily;
import fr.insee.rmes.modules.operations.families.domain.port.serverside.OperationFamilyRepository;
import fr.insee.rmes.modules.operations.legacy.queries.OperationQueries;
import fr.insee.rmes.modules.shared_kernel.domain.model.Language;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import fr.insee.rmes.modules.shared_kernel.infrastructure.publication.ObjectPublished;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.DiacriticSorter;
import fr.insee.rmes.utils.XhtmlToMarkdownUtils;
import java.util.ArrayList;
import java.util.List;
import org.apache.http.HttpStatus;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.vocabulary.DC;
import org.eclipse.rdf4j.model.vocabulary.DCTERMS;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.SKOS;
import org.eclipse.rdf4j.repository.RepositoryConnection;
import org.eclipse.rdf4j.repository.RepositoryException;
import org.eclipse.rdf4j.repository.RepositoryResult;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Repository;

@ServerSideAdaptor
@Repository
public class GraphDBOperationFamilyRepository implements OperationFamilyRepository {

    private final RepositoryGestion repositoryGestion;
    private final OperationFamilyQueries operationFamilyQueries;
    private final OperationQueries operationQueries;
    private final RepositoryPublication repositoryPublication;
    private final ResourcePublisher resourcePublisher;
    private final BauhausLanguagesProperties languages;
    private final ApplicationEventPublisher events;

    private final BauhausIriFactory iriFactory;

    public GraphDBOperationFamilyRepository(
            RepositoryGestion repositoryGestion,
            OperationFamilyQueries operationFamilyQueries,
            OperationQueries operationQueries,
            RepositoryPublication repositoryPublication,
            ResourcePublisher resourcePublisher,
            BauhausLanguagesProperties languages,
            ApplicationEventPublisher events,
            BauhausIriFactory iriFactory) {
        this.iriFactory = iriFactory;
        this.repositoryGestion = repositoryGestion;
        this.operationFamilyQueries = operationFamilyQueries;
        this.operationQueries = operationQueries;
        this.repositoryPublication = repositoryPublication;
        this.resourcePublisher = resourcePublisher;
        this.languages = languages;
        this.events = events;
    }

    @Override
    public List<PartialOperationFamily> getFamilies() throws RmesException {
        var families = this.repositoryGestion.getResponseAsArray(operationFamilyQueries.familiesQuery());

        return DiacriticSorter.sort(families, PartialOperationFamily[].class, PartialOperationFamily::label);
    }

    @Override
    public OperationFamily getFullFamily(String id) throws RmesException {
        var family = getFamily(id);
        var series = getFamilySeries(id);
        if (!series.isEmpty()) {
            family = family.withSeries(series);
        }

        var subjects = getFamilySubjects(id);
        if (!subjects.isEmpty()) {
            family = family.withSubject(subjects);
        }

        return family;
    }

    @Override
    public OperationFamily getFamily(String id) throws RmesException {
        var family = this.repositoryGestion.getResponseAsObject(operationFamilyQueries.familyQuery(id));

        if (family.isEmpty()) {
            throw new RmesNotFoundException("Family " + id + " not found", "Maybe id is wrong");
        }
        XhtmlToMarkdownUtils.convertJSONObject(family);

        List<String> contributors = new ArrayList<>();
        JSONUtils.stream(repositoryGestion.getResponseAsArray(
                        operationFamilyQueries.getContributors(familyIRI(id).toString())))
                .forEach(row -> contributors.add(row.getString("contributor")));
        return OperationFamily.fromJson(family).withContributors(contributors);
    }

    @Override
    public List<OperationFamilySeries> getFamilySeries(String id) throws RmesException {
        var array = repositoryGestion.getResponseAsArray(operationFamilyQueries.getSeries(id));
        List<OperationFamilySeries> series = new ArrayList<>();

        if (!array.isEmpty()) {
            JSONUtils.stream(array).forEach(attribute -> series.add(OperationFamilySeries.fromJSON(attribute)));
        }
        return series;
    }

    @Override
    public List<OperationFamilySubject> getFamilySubjects(String id) throws RmesException {
        var array = repositoryGestion.getResponseAsArray(operationFamilyQueries.getSubjects(id));
        List<OperationFamilySubject> subjects = new ArrayList<>();

        if (!array.isEmpty()) {
            JSONUtils.stream(array).forEach(attribute -> subjects.add(OperationFamilySubject.fromJSON(attribute)));
        }
        return subjects;
    }

    /**
     * Une ligne vide est le résultat d'une requête SPARQL sans solution : la filtrer évite de
     * renvoyer au front une série dont tous les champs sont nuls.
     */
    @Override
    public List<OperationFamilySeriesWithReport> getSeriesWithReport(String id) throws RmesException {
        var array = repositoryGestion.getResponseAsArray(operationFamilyQueries.seriesWithReportQuery(id));
        return JSONUtils.stream(array)
                .filter(series -> !series.isEmpty())
                .map(series -> new OperationFamilySeriesWithReport(
                        series.optString("id", null),
                        series.optString("labelLg1", null),
                        series.optString("labelLg2", null),
                        series.optString("idSims", null)))
                .toList();
    }

    @Override
    public String generateId() throws RmesException {
        var json = repositoryGestion.getResponseAsObject(operationQueries.lastId());
        if (json.isEmpty()) {
            return "1000";
        }
        String lastId = json.getString(Constants.ID);
        if (lastId.equals(Constants.UNDEFINED)) {
            return "1000";
        }
        return "s" + (Integer.parseInt(lastId) + 1);
    }

    @Override
    public boolean exists(String id) throws RmesException {
        return repositoryGestion.getResponseAsBoolean(
                operationQueries.checkIfFamOpeSerExists(familyIRI(id).toString()));
    }

    @Override
    public boolean isPrefLabelAlreadyUsed(String id, String prefLabel, Language language) throws RmesException {
        return repositoryGestion.getResponseAsBoolean(
                operationFamilyQueries.checkPrefLabelUnicity(id, prefLabel, language));
    }

    @Override
    public ValidationStatus getValidationStatus(String id) throws RmesException {
        var state = repositoryGestion.getResponseAsObject(operationQueries.getPublicationState(id));
        return ValidationStatus.fromValue(state.optString("state", null));
    }

    @Override
    public void save(OperationFamily family) throws RmesException {
        Model model = new LinkedHashModel();
        IRI familyURI = familyIRI(family.id());
        Resource graph = iriFactory.operationsGraph();

        /*Const*/
        model.add(familyURI, RDF.TYPE, INSEE.FAMILY, graph);
        model.add(familyURI, ADMS.HAS_IDENTIFIER, RdfTriples.string(family.id()), graph);
        /*Required*/
        model.add(familyURI, SKOS.PREF_LABEL, RdfTriples.string(family.prefLabelLg1(), lg1()), graph);
        model.add(familyURI, INSEE.VALIDATION_STATE, RdfTriples.string(family.validationState()), graph);
        /*Optional*/
        RdfTriples.addString(familyURI, SKOS.PREF_LABEL, family.prefLabelLg2(), lg2(), model, graph);
        RdfTriples.addStringMdToXhtml(familyURI, DCTERMS.ABSTRACT, family.abstractLg1(), lg1(), model, graph);
        RdfTriples.addStringMdToXhtml(familyURI, DCTERMS.ABSTRACT, family.abstractLg2(), lg2(), model, graph);
        RdfTriples.addDateTime(familyURI, DCTERMS.CREATED, family.created(), model, graph);
        RdfTriples.addDateTime(familyURI, DCTERMS.MODIFIED, family.modified(), model, graph);
        if (family.contributors() != null) {
            family.contributors()
                    .forEach(contributor -> RdfTriples.addUri(familyURI, DC.CONTRIBUTOR, contributor, model, graph));
        }

        repositoryGestion.keepHierarchicalOperationLinks(familyURI, model, iriFactory.operationsGraph());
        repositoryGestion.loadSimpleObject(familyURI, model);
    }

    @Override
    public void publish(String id) throws RmesException {
        IRI familyURI = familyIRI(id);
        Resource graph = iriFactory.operationsGraph();
        repositoryPublication.publishResource(
                resourcePublisher.tranformBaseURIToPublish(familyURI),
                triplesToPublish(familyURI, graph),
                Constants.FAMILY,
                graph);
        events.publishEvent(new ObjectPublished(familyURI, graph));
    }

    /**
     * Recopie des triplets de gestion vers la publication. L'état de validation et les liens
     * hiérarchiques restent dans le graphe de gestion : le graphe de publication ne porte que
     * la famille telle que le public la voit. La famille est lue et recopiée dans le graphe donné :
     * le contexte d'un triplet relu est {@code null} hors de GraphDB.
     */
    private Model triplesToPublish(IRI familyURI, Resource graph) throws RmesException {
        Model model = new LinkedHashModel();
        try (RepositoryConnection connection = repositoryGestion.getConnection();
                RepositoryResult<Statement> statements =
                        repositoryGestion.getStatements(connection, familyURI, graph)) {
            if (!statements.hasNext()) {
                throw new RmesNotFoundException(
                        ErrorCodes.FAMILY_UNKNOWN_ID, "Family not found", familyURI.getLocalName());
            }
            while (statements.hasNext()) {
                Statement statement = statements.next();
                String predicate = statement.getPredicate().toString();
                if (isPublished(predicate)) {
                    model.add(
                            resourcePublisher.tranformBaseURIToPublish(statement.getSubject()),
                            statement.getPredicate(),
                            statement.getObject(),
                            graph);
                }
            }
        } catch (RepositoryException e) {
            throw new RmesException(
                    HttpStatus.SC_INTERNAL_SERVER_ERROR, e.getMessage(), Constants.REPOSITORY_EXCEPTION);
        }
        return model;
    }

    private static boolean isPublished(String predicate) {
        return !predicate.endsWith("isValidated")
                && !predicate.endsWith("validationState")
                && !predicate.endsWith("hasPart")
                && !predicate.endsWith(Constants.PUBLISHER)
                && !predicate.endsWith(Constants.CONTRIBUTOR);
    }

    private IRI familyIRI(String id) {
        return iriFactory.objectIri(ObjectType.FAMILY, id);
    }

    private String lg1() {
        return languages.lg1();
    }

    private String lg2() {
        return languages.lg2();
    }
}
