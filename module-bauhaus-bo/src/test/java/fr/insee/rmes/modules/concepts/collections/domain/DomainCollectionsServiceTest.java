package fr.insee.rmes.modules.concepts.collections.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.never;

import fr.insee.rmes.modules.concepts.collections.domain.exceptions.CollectionAlreadyPublishedException;
import fr.insee.rmes.modules.concepts.collections.domain.exceptions.CollectionLabelAlreadyUsedException;
import fr.insee.rmes.modules.concepts.collections.domain.exceptions.CollectionsFetchException;
import fr.insee.rmes.modules.concepts.collections.domain.exceptions.CollectionsSaveException;
import fr.insee.rmes.modules.concepts.collections.domain.exceptions.InvalidCreateCollectionCommandException;
import fr.insee.rmes.modules.concepts.collections.domain.model.Collection;
import fr.insee.rmes.modules.concepts.collections.domain.model.CollectionDashboardItem;
import fr.insee.rmes.modules.concepts.collections.domain.model.CollectionId;
import fr.insee.rmes.modules.concepts.collections.domain.model.CollectionMember;
import fr.insee.rmes.modules.concepts.collections.domain.model.CollectionToValidate;
import fr.insee.rmes.modules.concepts.collections.domain.model.CompactCollection;
import fr.insee.rmes.modules.concepts.collections.domain.model.commands.CreateCollectionCommand;
import fr.insee.rmes.modules.concepts.collections.domain.model.commands.UpdateCollectionCommand;
import fr.insee.rmes.modules.concepts.collections.domain.port.serverside.CollectionsRepository;
import fr.insee.rmes.modules.concepts.concept.domain.exceptions.ConceptsFetchException;
import fr.insee.rmes.modules.concepts.concept.domain.model.ConceptExportSizes;
import fr.insee.rmes.modules.concepts.concept.domain.model.ConceptId;
import fr.insee.rmes.modules.concepts.concept.domain.model.ConceptNotesVolume;
import fr.insee.rmes.modules.concepts.concept.domain.port.serverside.ConceptsRepository;
import fr.insee.rmes.modules.shared_kernel.domain.model.LocalisedLabel;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import java.time.LocalDateTime;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class DomainCollectionsServiceTest {

    static final UUID uuid1 = UUID.fromString("bb2328d8-230e-4a23-9cb5-a5c483b79378");
    static final UUID uuid2 = UUID.fromString("6c55b4db-e7f3-40ac-bb71-5f3864bef088");
    static final CollectionId ID = new CollectionId(uuid1.toString());

    static final Collection COLLECTION = new Collection(
            ID,
            List.of(LocalisedLabel.ofDefaultLanguage("fr"), LocalisedLabel.ofAlternativeLanguage("en")),
            null,
            "Contributor",
            Collections.emptyList(),
            LocalDateTime.of(1982, 7, 19, 0, 0),
            null,
            ValidationStatus.UNPUBLISHED,
            null);

    static final CompactCollection[] COMPACT_COLLECTIONS = {
        new CompactCollection(ID, LocalisedLabel.ofDefaultLanguage("fr")),
        new CompactCollection(new CollectionId(uuid2.toString()), LocalisedLabel.ofAlternativeLanguage("en"))
    };

    CollectionsRepository collectionsRepository;

    ConceptsRepository conceptsRepository;

    DomainCollectionsService domainCollectionsService;

    @BeforeEach
    void resetDomainCollectionService() {
        collectionsRepository = Mockito.mock(CollectionsRepository.class);
        conceptsRepository = Mockito.mock(ConceptsRepository.class);
        domainCollectionsService = new DomainCollectionsService(collectionsRepository, conceptsRepository);
    }

    @Test
    void all_collections_should_be_returned() throws CollectionsFetchException {
        // Given
        when(collectionsRepository.getCollections()).thenReturn(Arrays.asList(COMPACT_COLLECTIONS));
        // When
        List<CompactCollection> allCollections = domainCollectionsService.getAllCollections();
        // Then
        assertThat(allCollections).containsExactlyInAnyOrder(COMPACT_COLLECTIONS);
    }

    @Test
    void found_collection_should_be_returned() throws CollectionsFetchException {
        // Given
        when(collectionsRepository.getCollection(ID)).thenReturn(Optional.of(COLLECTION));
        // When
        Optional<Collection> actualCollection = domainCollectionsService.getCollection(ID);
        // Then
        assertThat(actualCollection).contains(COLLECTION);
    }

    @Test
    void collection_id_should_be_returned_when_collection_is_created()
            throws InvalidCreateCollectionCommandException, CollectionsSaveException, CollectionsFetchException {
        when(collectionsRepository.getCollection(ID)).thenReturn(Optional.empty());
        CreateCollectionCommand command = new CreateCollectionCommand(
                ID.value(),
                List.of(LocalisedLabel.ofDefaultLanguage("value")),
                null,
                "HIE0010",
                null,
                Collections.emptyList());
        // When
        CollectionId collectionId = domainCollectionsService.createCollection(command);
        verify(collectionsRepository, times(1)).save(any());

        // Then
        assertThat(collectionId).isEqualTo(ID);
    }

    @Test
    void should_throw_when_collection_id_already_exists()
            throws CollectionsFetchException, InvalidCreateCollectionCommandException, CollectionsSaveException {
        when(collectionsRepository.getCollection(ID)).thenReturn(Optional.of(COLLECTION));
        CreateCollectionCommand command = new CreateCollectionCommand(
                ID.value(),
                List.of(LocalisedLabel.ofDefaultLanguage("value")),
                null,
                "HIE0010",
                null,
                Collections.emptyList());

        assertThrows(
                fr.insee.rmes.modules.concepts.collections.domain.exceptions.CollectionAlreadyExistsException.class,
                () -> domainCollectionsService.createCollection(command));

        verify(collectionsRepository, never()).save(any());
    }

    @Test
    void should_throw_when_label_is_already_used_by_another_collection() throws Throwable {
        when(collectionsRepository.getCollection(ID)).thenReturn(Optional.empty());
        when(collectionsRepository.getCollections())
                .thenReturn(List.of(new CompactCollection(
                        new CollectionId(uuid2.toString()), LocalisedLabel.ofDefaultLanguage("Énergie"))));
        CreateCollectionCommand command = new CreateCollectionCommand(
                ID.value(),
                List.of(LocalisedLabel.ofDefaultLanguage("energie")),
                null,
                "HIE0010",
                null,
                Collections.emptyList());

        assertThrows(
                CollectionLabelAlreadyUsedException.class, () -> domainCollectionsService.createCollection(command));

        verify(collectionsRepository, never()).save(any());
    }

    @Test
    void update_should_accept_the_label_the_collection_already_has() throws Throwable {
        when(collectionsRepository.getCollection(ID))
                .thenReturn(Optional.of(collectionWith(ValidationStatus.UNPUBLISHED)));
        when(collectionsRepository.getCollections())
                .thenReturn(List.of(new CompactCollection(ID, LocalisedLabel.ofDefaultLanguage("fr"))));

        domainCollectionsService.update(updateCommand());

        verify(collectionsRepository).update(any());
    }

    @Test
    void update_should_throw_when_label_is_used_by_another_collection() throws Throwable {
        when(collectionsRepository.getCollection(ID))
                .thenReturn(Optional.of(collectionWith(ValidationStatus.UNPUBLISHED)));
        when(collectionsRepository.getCollections())
                .thenReturn(List.of(new CompactCollection(
                        new CollectionId(uuid2.toString()), LocalisedLabel.ofDefaultLanguage("FR"))));

        assertThrows(CollectionLabelAlreadyUsedException.class, () -> domainCollectionsService.update(updateCommand()));

        verify(collectionsRepository, never()).update(any());
    }

    @Test
    void update_marks_modified_when_existing_collection_is_validated() throws Throwable {
        assertThat(validationStateSavedWhenUpdatingACollectionThatIs(ValidationStatus.VALIDATED))
                .isEqualTo(ValidationStatus.MODIFIED);
    }

    @Test
    void update_stays_unpublished_when_existing_collection_is_unpublished() throws Throwable {
        assertThat(validationStateSavedWhenUpdatingACollectionThatIs(ValidationStatus.UNPUBLISHED))
                .isEqualTo(ValidationStatus.UNPUBLISHED);
    }

    private ValidationStatus validationStateSavedWhenUpdatingACollectionThatIs(ValidationStatus existingState)
            throws Throwable {
        Collection existing = collectionWith(existingState);
        when(collectionsRepository.getCollection(ID)).thenReturn(Optional.of(existing));

        domainCollectionsService.update(updateCommand());

        ArgumentCaptor<Collection> captor = ArgumentCaptor.forClass(Collection.class);
        verify(collectionsRepository).update(captor.capture());
        return captor.getValue().validationState();
    }

    private static Collection collectionWith(ValidationStatus state) {
        return new Collection(
                ID,
                List.of(LocalisedLabel.ofDefaultLanguage("fr")),
                "creator",
                null,
                Collections.emptyList(),
                LocalDateTime.now(),
                null,
                state,
                Collections.emptyList());
    }

    private static UpdateCollectionCommand updateCommand() throws Throwable {
        return new UpdateCollectionCommand(
                ID.value(),
                List.of(LocalisedLabel.ofDefaultLanguage("fr")),
                null,
                "creator",
                null,
                Collections.emptyList());
    }

    @Test
    void dashboard_items_should_be_returned() throws CollectionsFetchException {
        // Given
        var dashboardItem = new CollectionDashboardItem(
                ID, "Label", "2024-01-01T10:00:00", null, ValidationStatus.UNPUBLISHED, "creator1", 2);
        when(collectionsRepository.getDashboard()).thenReturn(List.of(dashboardItem));
        // When
        var result = domainCollectionsService.getDashboard();
        // Then
        assertThat(result).containsExactly(dashboardItem);
    }

    @Test
    void collections_to_validate_should_be_returned() throws CollectionsFetchException {
        // Given
        var toValidate = new CollectionToValidate(ID, "Label", "creator1");
        when(collectionsRepository.getToValidate()).thenReturn(List.of(toValidate));
        // When
        var result = domainCollectionsService.getToValidate();
        // Then
        assertThat(result).containsExactly(toValidate);
    }

    @Test
    void collection_members_should_be_returned() throws CollectionsFetchException {
        // Given
        var member = new CollectionMember("c00001", "Label FR", "Label EN");
        when(collectionsRepository.getCollectionMembers(ID)).thenReturn(List.of(member));
        // When
        var result = domainCollectionsService.getCollectionMembers(ID);
        // Then
        assertThat(result).containsExactly(member);
    }

    @Test
    void sync_should_link_new_collections() throws CollectionsSaveException, CollectionsFetchException {
        when(collectionsRepository.getCollectionIdsByConceptId("c00001")).thenReturn(Collections.emptyList());

        domainCollectionsService.syncConceptCollections("c00001", List.of(uuid1.toString()));

        verify(collectionsRepository, times(1)).linkConceptToCollection(ID, "c00001");
        verify(collectionsRepository, never()).unlinkConceptFromCollection(any(), any());
    }

    @Test
    void sync_should_unlink_removed_collections() throws CollectionsSaveException, CollectionsFetchException {
        when(collectionsRepository.getCollectionIdsByConceptId("c00001")).thenReturn(List.of(uuid1.toString()));

        domainCollectionsService.syncConceptCollections("c00001", Collections.emptyList());

        verify(collectionsRepository, never()).linkConceptToCollection(any(), any());
        verify(collectionsRepository, times(1)).unlinkConceptFromCollection(ID, "c00001");
    }

    @Test
    void sync_should_link_and_unlink_when_collections_change()
            throws CollectionsSaveException, CollectionsFetchException {
        CollectionId ID2 = new CollectionId(uuid2.toString());
        when(collectionsRepository.getCollectionIdsByConceptId("c00001")).thenReturn(List.of(uuid1.toString()));

        domainCollectionsService.syncConceptCollections("c00001", List.of(uuid2.toString()));

        verify(collectionsRepository, times(1)).linkConceptToCollection(ID2, "c00001");
        verify(collectionsRepository, times(1)).unlinkConceptFromCollection(ID, "c00001");
    }

    @Test
    void sync_should_do_nothing_when_collections_unchanged()
            throws CollectionsSaveException, CollectionsFetchException {
        when(collectionsRepository.getCollectionIdsByConceptId("c00001")).thenReturn(List.of(uuid1.toString()));

        domainCollectionsService.syncConceptCollections("c00001", List.of(uuid1.toString()));

        verify(collectionsRepository, never()).linkConceptToCollection(any(), any());
        verify(collectionsRepository, never()).unlinkConceptFromCollection(any(), any());
    }

    @Test
    void sync_should_do_nothing_when_new_collections_is_empty_and_current_is_empty()
            throws CollectionsSaveException, CollectionsFetchException {
        when(collectionsRepository.getCollectionIdsByConceptId("c00001")).thenReturn(Collections.emptyList());

        domainCollectionsService.syncConceptCollections("c00001", Collections.emptyList());

        verify(collectionsRepository, never()).linkConceptToCollection(any(), any());
        verify(collectionsRepository, never()).unlinkConceptFromCollection(any(), any());
    }

    @Test
    void validate_should_succeed_when_all_collections_exist() throws CollectionsFetchException {
        when(collectionsRepository.findExistingCollectionIds(List.of(uuid1.toString())))
                .thenReturn(Set.of(uuid1.toString()));

        assertDoesNotThrow(() -> domainCollectionsService.validateCollections(List.of(uuid1.toString())));
    }

    @Test
    void validate_should_throw_when_collection_does_not_exist()
            throws CollectionsFetchException, CollectionsSaveException {
        when(collectionsRepository.findExistingCollectionIds(List.of("unknown-collection")))
                .thenReturn(Set.of());

        assertThrows(
                CollectionsFetchException.class,
                () -> domainCollectionsService.validateCollections(List.of("unknown-collection")));

        verify(collectionsRepository, never()).linkConceptToCollection(any(), any());
        verify(collectionsRepository, never()).unlinkConceptFromCollection(any(), any());
    }

    @Test
    void validate_should_do_nothing_when_list_is_empty() throws CollectionsFetchException {
        assertDoesNotThrow(() -> domainCollectionsService.validateCollections(Collections.emptyList()));

        verify(collectionsRepository, never()).findExistingCollectionIds(any());
    }

    @Test
    void publish_should_throw_when_a_collection_is_already_published()
            throws CollectionsFetchException, CollectionsSaveException {
        givenAnExistingCollectionWhoseValidatedIdsAre(Set.of(uuid1.toString()));

        CollectionAlreadyPublishedException exception = assertThrows(
                CollectionAlreadyPublishedException.class,
                () -> domainCollectionsService.publishCollections(List.of(ID)));

        assertThat(exception.getMessage()).contains(uuid1.toString());
        verify(collectionsRepository, never()).publishCollections(any());
    }

    @Test
    void publish_should_succeed_when_no_collection_is_already_published()
            throws CollectionsFetchException, CollectionsSaveException {
        givenAnExistingCollectionWhoseValidatedIdsAre(Set.of());

        assertDoesNotThrow(() -> domainCollectionsService.publishCollections(List.of(ID)));

        verify(collectionsRepository).publishCollections(List.of(ID));
    }

    @Test
    void export_sizes_add_up_the_documents_of_each_collection()
            throws CollectionsFetchException, ConceptsFetchException {
        var otherId = new CollectionId(uuid2.toString());
        var c1 = new ConceptNotesVolume(new ConceptId("c1"), 1_000, 300, 200);
        var c2 = new ConceptNotesVolume(new ConceptId("c2"), 2_000, 600, 400);
        when(collectionsRepository.getCollectionMembers(ID))
                .thenReturn(List.of(new CollectionMember("c1", "Un", null)));
        when(collectionsRepository.getCollectionMembers(otherId))
                .thenReturn(List.of(new CollectionMember("c1", "Un", null), new CollectionMember("c2", "Deux", null)));
        when(conceptsRepository.findNotesVolumes(List.of("c1"))).thenReturn(List.of(c1));
        when(conceptsRepository.findNotesVolumes(List.of("c1", "c2"))).thenReturn(List.of(c1, c2));

        var sizes = domainCollectionsService.estimateExportSizes(List.of(ID, otherId));

        assertThat(sizes).isEqualTo(ConceptExportSizes.ofCollections(List.of(List.of(c1), List.of(c1, c2))));
    }

    private void givenAnExistingCollectionWhoseValidatedIdsAre(Set<String> validatedIds)
            throws CollectionsFetchException {
        when(collectionsRepository.findExistingCollectionIds(List.of(uuid1.toString())))
                .thenReturn(Set.of(uuid1.toString()));
        when(collectionsRepository.findValidatedCollectionIds(List.of(uuid1.toString())))
                .thenReturn(validatedIds);
    }
}
