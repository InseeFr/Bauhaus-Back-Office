package fr.insee.rmes.modules.operations.legacy.services.documentations.documents;

import static fr.insee.rmes.PropertiesKeys.DOCUMENTS_BASE_URI;
import static fr.insee.rmes.PropertiesKeys.LINKS_BASE_URI;
import static org.mockito.Mockito.when;

import fr.insee.rmes.DocumentsStorageProperties;
import fr.insee.rmes.config.DocumentationsPropertiesStub;
import fr.insee.rmes.config.GraphsPropertiesStub;
import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.modules.commons.configuration.StorageProperties;
import fr.insee.rmes.modules.commons.domain.port.serverside.FilesOperations;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausIriFactory;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.BauhausUriBuilder;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.RepositoryPublication;
import fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher;
import fr.insee.rmes.modules.operations.legacy.queries.OperationDocumentsQueries;
import fr.insee.rmes.modules.operations.legacy.services.OperationsParentRepository;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import fr.insee.rmes.utils.IdGenerator;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Optional;
import org.mockito.Mock;

/** Socle des tests de {@link DocumentsUtils} : ses collaborateurs simulés et les fabriques communes. */
abstract class AbstractDocumentsRepositoryTest {

    @Mock
    RepositoryGestion repoGestion;

    @Mock
    IdGenerator idGenerator;

    @Mock
    RepositoryPublication repositoryPublication;

    @Mock
    ResourcePublisher resourcePublisher;

    @Mock
    OperationsParentRepository operationsParentRepository;

    @Mock
    FilesOperations filesOperations;

    @Mock
    StorageProperties storageProperties;

    @Mock
    OperationDocumentsQueries operationDocumentsQueries;

    @Mock
    DocumentsStorageProperties documentsStorage;

    DocumentsRepository documentsRepository;

    /** Documents sous http://bauhaus/documents/document, liens sous http://bauhaus/documents/page. */
    static BauhausIriFactory documentAndLinkIriFactory() {
        return new BauhausIriFactory(
                GraphsPropertiesStub.stub(),
                new BauhausUriBuilder("http://id.insee.fr/", "http://bauhaus/", name -> switch (name) {
                    case DOCUMENTS_BASE_URI -> Optional.of("documents/document");
                    case LINKS_BASE_URI -> Optional.of("documents/page");
                    default -> Optional.empty();
                }),
                DocumentationsPropertiesStub.stub());
    }

    DocumentsRepository newDocumentsRepository() {
        return new DocumentsRepository(
                repoGestion,
                idGenerator,
                repositoryPublication,
                resourcePublisher,
                filesOperations,
                storageProperties,
                operationDocumentsQueries,
                documentAndLinkIriFactory());
    }

    /** Le stockage gestion des documents est {@code storageFolder}, et ce dossier existe. */
    void givenExistingStorageFolder(Path storageFolder) {
        when(documentsStorage.storageGestion()).thenReturn(storageFolder.toString());
        when(storageProperties.directoryGestion()).thenReturn(storageFolder.toString());
        when(filesOperations.exists(storageFolder.toString())).thenReturn(true);
    }

    static String detailsOf(Throwable thrown) {
        return ((RmesException) thrown).getDetails();
    }

    static InputStream content(String content) {
        return new ByteArrayInputStream(content.getBytes());
    }
}
