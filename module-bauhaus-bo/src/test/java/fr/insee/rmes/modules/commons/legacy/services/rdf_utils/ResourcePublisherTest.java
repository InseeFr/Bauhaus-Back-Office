package fr.insee.rmes.modules.commons.legacy.services.rdf_utils;

import static fr.insee.rmes.modules.commons.legacy.services.rdf_utils.ResourcePublisher.stringEndsWithItemFromList;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.insee.rmes.Constants;
import fr.insee.rmes.modules.shared_kernel.domain.model.ValidationStatus;
import fr.insee.rmes.rdf_utils.RepositoryGestion;
import org.eclipse.rdf4j.model.Resource;
import org.eclipse.rdf4j.model.base.InternedIRI;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;

class ResourcePublisherTest {

    @Mock
    RepositoryGestion repositoryGestion;

    @Mock
    RepositoryPublication repositoryPublication;

    @Test
    void shouldTranformBaseURIToPublishWithoutConvertToUriFormat() {

        Resource myResource1 = new InternedIRI("myNamespace", "mylocalName");
        Resource myResource2 = new InternedIRI("gestion.baseURI", ".mylocalName");
        ResourcePublisher myResourcePublisher = new ResourcePublisher(
                "gestion.baseURI.", "publication.baseURI.", repositoryGestion, repositoryPublication);

        boolean myResponse1 = !myResource1.toString().contains(myResourcePublisher.baseUriGestion());
        String myResponse2 = myResource2
                .toString()
                .replace(myResourcePublisher.baseUriGestion(), myResourcePublisher.baseUriPublication());

        assertTrue(myResponse1 && ("publication.baseURI.mylocalName").equals(myResponse2));
    }

    @Test
    void shouldTVerifyStringEndsWithItemFromList() {
        String inputStr = "Bauhaus-Back-Office";
        String[] items1 = {"Office", "pdf", "fr"};
        String[] items2 = {"en", "pdf", "fr"};
        boolean response1 = stringEndsWithItemFromList(inputStr, items1);
        boolean response2 = !stringEndsWithItemFromList(inputStr, items2);
        assertTrue(response1 && response2);
    }

    @Test
    void testIsUnpublished() {
        String unpublishedStatus = ValidationStatus.UNPUBLISHED.getValue();
        assertTrue(ResourcePublisher.isUnublished(unpublishedStatus));

        String undefinedStatus = Constants.UNDEFINED;
        assertTrue(ResourcePublisher.isUnublished(undefinedStatus));

        String otherStatus = "OTHER_STATUS";
        assertFalse(ResourcePublisher.isUnublished(otherStatus));

        assertFalse(ResourcePublisher.isUnublished(null));
    }

    @Test
    void testIsPublished() {
        assertTrue(ResourcePublisher.isPublished(ValidationStatus.VALIDATED.getValue()));
        assertTrue(ResourcePublisher.isPublished("validated"));

        assertFalse(ResourcePublisher.isPublished(ValidationStatus.MODIFIED.getValue()));
        assertFalse(ResourcePublisher.isPublished(ValidationStatus.UNPUBLISHED.getValue()));
        assertFalse(ResourcePublisher.isPublished(Constants.UNDEFINED));
        assertFalse(ResourcePublisher.isPublished(null));
    }
}
