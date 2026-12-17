package fr.insee.rmes.modules.concepts.legacy.services.collections;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.json.JSONUtils;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.concepts.collections.infrastructure.graphdb.GraphDBCollectionProperties;
import fr.insee.rmes.modules.concepts.legacy.services.publication.ConceptsPublication;
import fr.insee.rmes.modules.shared_kernel.infrastructure.publication.ObjectPublished;
import org.eclipse.rdf4j.model.IRI;
import org.json.JSONArray;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Repository;

@Repository
public class LegacyCollectionsRepository {

    static final Logger logger = LoggerFactory.getLogger(LegacyCollectionsRepository.class);

    private final ConceptsPublication conceptsPublication;
    private final GraphDBCollectionProperties collectionProperties;
    private final ApplicationEventPublisher events;
    private final BauhausIriFactory iriFactory;

    public LegacyCollectionsRepository(
            ConceptsPublication conceptsPublication,
            GraphDBCollectionProperties collectionProperties,
            ApplicationEventPublisher events,
            BauhausIriFactory iriFactory) {
        this.conceptsPublication = conceptsPublication;
        this.collectionProperties = collectionProperties;
        this.events = events;
        this.iriFactory = iriFactory;
    }

    /**
     * Publie les collections une à une : chacune n'est annoncée publiée, donc passée « Validated » par
     * l'écouteur, qu'une fois sa copie publique faite. Un échec laisse la collection et les suivantes
     * dans leur statut, re-validables.
     */
    public void collectionsValidation(JSONArray collectionsToValidate) throws RmesException {
        for (String collectionId : JSONUtils.jsonArrayToList(collectionsToValidate)) {
            IRI collectionURI = collectionProperties.getResourceIRI(collectionId);
            logger.info("Validate collection : {}", collectionURI);
            conceptsPublication.publishCollection(new JSONArray().put(collectionId), iriFactory.conceptGraph());
            events.publishEvent(new ObjectPublished(collectionURI, iriFactory.conceptGraph()));
        }
    }
}
