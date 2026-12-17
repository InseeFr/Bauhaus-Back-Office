package fr.insee.rmes.modules.classifications.nomenclatures.infrastructure.graphdb;

import fr.insee.rmes.BauhausLanguagesProperties;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.exceptions.RmesBadRequestException;
import fr.insee.rmes.graphdb.ontologies.INSEE;
import fr.insee.rmes.graphdb.ontologies.PAV;
import fr.insee.rmes.graphdb.ontologies.XKOS;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItem;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItemAltLabel;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItemDetail;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.ClassificationItemNotes;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.Narrower;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.model.PartialClassificationItem;
import fr.insee.rmes.modules.classifications.nomenclatures.domain.port.serverside.ClassificationItemsRepository;
import fr.insee.rmes.modules.commons.hexagonal.ServerSideAdaptor;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RdfTriples;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.Deserializer;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Model;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.impl.LinkedHashModel;
import org.eclipse.rdf4j.model.vocabulary.DCTERMS;
import org.eclipse.rdf4j.model.vocabulary.RDF;
import org.eclipse.rdf4j.model.vocabulary.SKOS;
import org.eclipse.rdf4j.model.vocabulary.SKOSXL;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

@ServerSideAdaptor
@Repository
public class GraphDBClassificationItemsRepository implements ClassificationItemsRepository {
    private final BauhausIriFactory iriFactory;

    private static final String FIRST_VERSION = "1";

    static final Logger logger = LoggerFactory.getLogger(GraphDBClassificationItemsRepository.class);

    ClassificationNoteWriter classificationNoteService;
    RepositoryGestion repoGestion;
    BauhausLanguagesProperties languages;
    ClassificationItemsQueries classificationItemsQueries;
    ClassificationsQueries classificationsQueries;

    public GraphDBClassificationItemsRepository(
            ClassificationNoteWriter classificationNoteService,
            RepositoryGestion repoGestion,
            BauhausLanguagesProperties languages,
            ClassificationItemsQueries classificationItemsQueries,
            ClassificationsQueries classificationsQueries,
            BauhausIriFactory iriFactory) {
        this.classificationsQueries = classificationsQueries;
        this.classificationNoteService = classificationNoteService;
        this.repoGestion = repoGestion;
        this.languages = languages;
        this.classificationItemsQueries = classificationItemsQueries;
        this.iriFactory = iriFactory;
    }

    @Override
    public List<PartialClassificationItem> getItems(String classificationId) throws RmesException {
        return List.of(Deserializer.deserializeJSONArray(
                repoGestion.getResponseAsArray(classificationsQueries.classificationItemsQuery(classificationId)),
                PartialClassificationItem[].class));
    }

    @Override
    public ClassificationItemDetail getItem(String classificationId, String itemId) throws RmesException {
        ClassificationItemDetail item = Deserializer.deserializeJSONObject(
                repoGestion.getResponseAsObject(classificationItemsQueries.itemQuery(classificationId, itemId)),
                ClassificationItemDetail.class);
        List<ClassificationItemAltLabel> altLabels = List.of(Deserializer.deserializeJSONArray(
                repoGestion.getResponseAsArray(classificationItemsQueries.itemAltQuery(classificationId, itemId)),
                ClassificationItemAltLabel[].class));
        return altLabels.isEmpty() ? item : item.withAltLabels(altLabels);
    }

    @Override
    public ClassificationItemNotes getItemNotes(String classificationId, String itemId, int conceptVersion)
            throws RmesException {
        return Deserializer.deserializeJSONObject(
                repoGestion.getResponseAsObject(
                        classificationItemsQueries.itemNotesQuery(classificationId, itemId, conceptVersion)),
                ClassificationItemNotes.class);
    }

    @Override
    public List<Narrower> getItemNarrowers(String classificationId, String itemId) throws RmesException {
        return List.of(Deserializer.deserializeJSONArray(
                repoGestion.getResponseAsArray(classificationItemsQueries.itemNarrowersQuery(classificationId, itemId)),
                Narrower[].class));
    }

    @Override
    public void updateItem(String classificationId, ClassificationItem item) throws RmesException {
        String itemUri = repoGestion
                .getResponseAsObject(classificationsQueries.classificationItemQueryUri(classificationId, item.getId()))
                .getString("item");
        updateClassificationItem(item, itemUri, classificationId);
    }

    void updateClassificationItem(ClassificationItem item, String itemUri, String classificationId)
            throws RmesException {
        this.validate(item);

        JSONObject previousItem =
                repoGestion.getResponseAsObject(classificationItemsQueries.itemQuery(classificationId, item.getId()));

        Model model = new LinkedHashModel();

        Resource graph = iriFactory.codesListGraph(classificationId);

        IRI classificationItemIri = RdfTriples.iriAsIs(itemUri);

        repoGestion.deleteTripletByPredicate(classificationItemIri, SKOS.PREF_LABEL, graph, null);

        model.add(
                classificationItemIri,
                SKOS.PREF_LABEL,
                RdfTriples.string(item.getPrefLabelLg1(), languages.lg1()),
                graph);
        model.add(
                classificationItemIri,
                SKOS.PREF_LABEL,
                RdfTriples.string(item.getPrefLabelLg2(), languages.lg2()),
                graph);

        repoGestion.deleteTripletByPredicate(classificationItemIri, SKOS.ALT_LABEL, graph, null);

        if (item.getAltLabelLg1() != null) {
            model.add(
                    classificationItemIri,
                    SKOS.ALT_LABEL,
                    RdfTriples.string(item.getAltLabelLg1(), languages.lg1()),
                    graph);
        }

        if (item.getAltLabelLg2() != null) {
            model.add(
                    classificationItemIri,
                    SKOS.ALT_LABEL,
                    RdfTriples.string(item.getAltLabelLg2(), languages.lg2()),
                    graph);
        }

        repoGestion.deleteTripletByPredicate(classificationItemIri, SKOS.BROADER, graph, null);
        if (item.getBroaderURI() != null) {

            if (previousItem.has("broaderURI")) {
                repoGestion.deleteTripletByPredicateAndValue(
                        RdfTriples.iriAsIs(previousItem.getString("broaderURI")),
                        SKOS.NARROWER,
                        graph,
                        null,
                        classificationItemIri);
            }
            IRI broaderIri = RdfTriples.iriAsIs(item.getBroaderURI());
            model.add(broaderIri, SKOS.NARROWER, classificationItemIri, graph);
            model.add(classificationItemIri, SKOS.BROADER, broaderIri, graph);
        }

        if (item.getAltLabels() != null) {
            item.getAltLabels().forEach(altLabel -> {
                IRI altLabelIri = null;
                try {
                    altLabelIri = RdfTriples.iriAsIs(altLabel.getShortLabelUri());
                    repoGestion.deleteTripletByPredicate(altLabelIri, SKOSXL.LITERAL_FORM, graph, null);
                    if (altLabel.getShortLabelLg1() != null) {
                        model.add(
                                altLabelIri,
                                SKOSXL.LITERAL_FORM,
                                RdfTriples.string(altLabel.getShortLabelLg1(), languages.lg1()),
                                graph);
                    }
                    if (altLabel.getShortLabelLg2() != null) {
                        model.add(
                                altLabelIri,
                                SKOSXL.LITERAL_FORM,
                                RdfTriples.string(altLabel.getShortLabelLg2(), languages.lg2()),
                                graph);
                    }
                } catch (RmesException _) {
                    logger.error("The altLabel {} can not be deleted", altLabelIri);
                }
            });
        }

        writeNote(
                graph,
                classificationItemIri,
                SKOS.DEFINITION,
                new NoteLanguage(
                        item.getDefinitionLg1Uri(),
                        item.getDefinitionLg1(),
                        item.getDefinitionLg1ValidFrom(),
                        item.getDefinitionLg1ValidUntil()),
                new NoteLanguage(
                        item.getDefinitionLg2Uri(),
                        item.getDefinitionLg2(),
                        item.getDefinitionLg2ValidFrom(),
                        item.getDefinitionLg2ValidUntil()),
                model);
        writeNote(
                graph,
                classificationItemIri,
                SKOS.SCOPE_NOTE,
                new NoteLanguage(
                        item.getScopeNoteLg1Uri(),
                        item.getScopeNoteLg1(),
                        item.getScopeNoteLg1ValidFrom(),
                        item.getScopeNoteLg1ValidUntil()),
                new NoteLanguage(
                        item.getScopeNoteLg2Uri(),
                        item.getScopeNoteLg2(),
                        item.getScopeNoteLg2ValidFrom(),
                        item.getScopeNoteLg2ValidUntil()),
                model);
        writeNote(
                graph,
                classificationItemIri,
                XKOS.CORE_CONTENT_NOTE,
                new NoteLanguage(
                        item.getCoreContentNoteLg1Uri(),
                        item.getCoreContentNoteLg1(),
                        item.getCoreContentNoteLg1ValidFrom(),
                        item.getCoreContentNoteLg1ValidUntil()),
                new NoteLanguage(
                        item.getCoreContentNoteLg2Uri(),
                        item.getCoreContentNoteLg2(),
                        item.getCoreContentNoteLg2ValidFrom(),
                        item.getCoreContentNoteLg2ValidUntil()),
                model);
        writeNote(
                graph,
                classificationItemIri,
                XKOS.ADDITIONAL_CONTENT_NOTE,
                new NoteLanguage(
                        item.getAdditionalContentNoteLg1Uri(),
                        item.getAdditionalContentNoteLg1(),
                        item.getAdditionalContentNoteLg1ValidFrom(),
                        item.getAdditionalContentNoteLg1ValidUntil()),
                new NoteLanguage(
                        item.getAdditionalContentNoteLg2Uri(),
                        item.getAdditionalContentNoteLg2(),
                        item.getAdditionalContentNoteLg2ValidFrom(),
                        item.getAdditionalContentNoteLg2ValidUntil()),
                model);
        writeNote(
                graph,
                classificationItemIri,
                XKOS.EXCLUSION_NOTE,
                new NoteLanguage(
                        item.getExclusionNoteLg1Uri(),
                        item.getExclusionNoteLg1(),
                        item.getExclusionNoteLg1ValidFrom(),
                        item.getExclusionNoteLg1ValidUntil()),
                new NoteLanguage(
                        item.getExclusionNoteLg2Uri(),
                        item.getExclusionNoteLg2(),
                        item.getExclusionNoteLg2ValidFrom(),
                        item.getExclusionNoteLg2ValidUntil()),
                model);
        writeNote(
                graph,
                classificationItemIri,
                SKOS.CHANGE_NOTE,
                new NoteLanguage(
                        item.getChangeNoteLg1Uri(),
                        item.getChangeNoteLg1(),
                        item.getChangeNoteLg1ValidFrom(),
                        item.getChangeNoteLg1ValidUntil()),
                new NoteLanguage(
                        item.getChangeNoteLg2Uri(),
                        item.getChangeNoteLg2(),
                        item.getChangeNoteLg2ValidFrom(),
                        item.getChangeNoteLg2ValidUntil()),
                model);

        updateValidationState(classificationItemIri, graph, model, previousItem);

        repoGestion.loadSimpleObjectWithoutDeletion(classificationItemIri, model, null);
    }

    /**
     * Updates the 3-state publication status of an item (provisoire / provisoire déjà publié / publié).
     * Editing an already-published item (Validated or Modified) moves it to Modified, otherwise it stays Unpublished.
     * The legacy boolean {@code insee:isValidated} triple is dropped in favour of {@code insee:validationState}.
     */
    private void updateValidationState(IRI itemIri, Resource graph, Model model, JSONObject previousItem)
            throws RmesException {
        repoGestion.deleteTripletByPredicate(itemIri, INSEE.IS_VALIDATED, graph, null);
        repoGestion.deleteTripletByPredicate(itemIri, INSEE.VALIDATION_STATE, graph, null);

        ValidationStatus newState =
                wasPublished(previousItem) ? ValidationStatus.MODIFIED : ValidationStatus.UNPUBLISHED;
        model.add(itemIri, INSEE.VALIDATION_STATE, RdfTriples.string(newState), graph);
    }

    private boolean wasPublished(JSONObject previousItem) {
        if (previousItem == null) {
            return false;
        }
        String previousState = previousItem.optString("validationState", null);
        if (previousState == null) {
            // legacy data still carrying the boolean insee:isValidated
            return previousItem.optBoolean("isValidated", false);
        }
        return ValidationStatus.VALIDATED.getValue().equalsIgnoreCase(previousState)
                || ValidationStatus.MODIFIED.getValue().equalsIgnoreCase(previousState);
    }

    private record NoteLanguage(String uri, String text, String validFrom, String validUntil) {}

    private void writeNote(Resource graph, IRI itemIri, IRI predicate, NoteLanguage lg1, NoteLanguage lg2, Model model)
            throws RmesException {
        String lg1Uri = lg1.uri();
        String lg2Uri = lg2.uri();
        if (StringUtils.isEmpty(lg1Uri)) {
            lg1Uri = createMissingLanguage(
                    graph, itemIri, predicate, lg2Uri, lg1.text(), languages.lg2(), languages.lg1(), model);
        }
        if (StringUtils.isEmpty(lg2Uri)) {
            lg2Uri = createMissingLanguage(
                    graph, itemIri, predicate, lg1Uri, lg2.text(), languages.lg1(), languages.lg2(), model);
        }
        writeLanguage(graph, lg1Uri, lg1, model);
        writeLanguage(graph, lg2Uri, lg2, model);
    }

    private void writeLanguage(Resource graph, String uri, NoteLanguage note, Model model) throws RmesException {
        classificationNoteService.addNotes(graph, uri, note.text(), model);
        classificationNoteService.addValidity(graph, uri, note.validFrom(), note.validUntil(), model);
    }

    private String createMissingLanguage(
            Resource graph,
            IRI itemIri,
            IRI predicate,
            String siblingUri,
            String text,
            String siblingLanguage,
            String language,
            Model model) {
        if (StringUtils.isBlank(text) || StringUtils.isEmpty(siblingUri)) {
            return null;
        }
        Matcher matcher = Pattern.compile("^(.+)/v\\d+/" + Pattern.quote(siblingLanguage) + "$")
                .matcher(siblingUri);
        if (!matcher.matches()) {
            return null;
        }
        String uri = matcher.group(1) + "/v1/" + language;
        IRI note = RdfTriples.iriAsIs(uri);
        model.add(itemIri, predicate, note, graph);
        model.add(note, RDF.TYPE, XKOS.EXPLANATORY_NOTE, graph);
        model.add(note, PAV.VERSION, RdfTriples.integer(FIRST_VERSION), graph);
        model.add(note, INSEE.CONCEPT_VERSION, RdfTriples.integer(FIRST_VERSION), graph);
        model.add(note, DCTERMS.LANGUAGE, RdfTriples.language(language), graph);
        return uri;
    }

    private void validate(ClassificationItem item) throws RmesBadRequestException {
        if (item.getPrefLabelLg1() == null) {
            throw new RmesBadRequestException("The property prefLabelLg1 is required");
        }
        if (item.getPrefLabelLg2() == null) {
            throw new RmesBadRequestException("The property prefLabelLg2 is required");
        }
    }
}
