package fr.insee.rmes.modules.concepts.legacy.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import fr.insee.rmes.domain.exceptions.RmesException;
import fr.insee.rmes.utils.ExportResponseBuilder;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ResponseEntity;

/** Bouchonnage et vérification de l'export ODT, partagés par les tests des exports de concepts et de collections. */
public final class OdtExportStubs {

    private OdtExportStubs() {}

    /** L'export ODT du mock {@code exportUtils} renvoie une réponse vide, qui est retournée. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static ResponseEntity<?> givenOdtExportResponse(ExportResponseBuilder exportResponseBuilder)
            throws RmesException {
        ResponseEntity<?> expectedResponse = ResponseEntity.ok(new ByteArrayResource(new byte[0]));
        when(exportResponseBuilder.exportAsODT(
                        anyString(), anyMap(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn((ResponseEntity) expectedResponse);
        return expectedResponse;
    }

    public static void assertSameResponseExportedOnceAsOdt(
            ExportResponseBuilder exportResponseBuilder, ResponseEntity<?> expectedResponse, ResponseEntity<?> result)
            throws RmesException {
        assertNotNull(result);
        assertEquals(expectedResponse, result);
        verify(exportResponseBuilder, times(1))
                .exportAsODT(anyString(), anyMap(), anyString(), anyString(), anyString(), anyString());
    }
}
