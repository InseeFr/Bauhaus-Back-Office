package fr.insee.rmes.modules.ddi.physical_instances.webservice;

import fr.insee.rmes.modules.commons.webservice.ApiError;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.DdiItemNotFoundException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.DuplicateDdiValueException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.InvalidReuseVariablesException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.InvalidRolloverException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.InvalidSentinelValuesException;
import fr.insee.rmes.modules.ddi.physical_instances.domain.exceptions.MissingSchemeException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Erreurs des contrôleurs DDI, au format de l'ADR-1264 : {@code message} (anglais, repli) et, pour
 * les erreurs fréquentes, un {@code code} que le front traduit. Tout le reste remonte au filet
 * {@code UnexpectedErrorHandler} (500 {@code {message}}) : les contrôleurs n'interceptent plus eux-mêmes.
 *
 * <p>Ordre explicite : doit passer avant le filet global des erreurs imprévues.
 */
@RestControllerAdvice(basePackageClasses = DdiExceptionHandler.class)
@Order(3)
public class DdiExceptionHandler {

    static final String COLECTICA_UNAVAILABLE = "COLECTICA_UNAVAILABLE";

    private static final Logger logger = LoggerFactory.getLogger(DdiExceptionHandler.class);

    /** Groupe, étude ou instance physique inconnus de Colectica. */
    @ExceptionHandler(DdiItemNotFoundException.class)
    public ResponseEntity<ApiError> handleItemNotFound(DdiItemNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ApiError(ex.getMessage(), ex.code().name(), ex.params()));
    }

    /** Valeurs sentinelles (#1566) : labels obligatoires manquants dans le payload de save. */
    @ExceptionHandler(InvalidSentinelValuesException.class)
    public ResponseEntity<ApiError> handleInvalidSentinelValues(InvalidSentinelValuesException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ApiError(ex.getMessage(), ex.code().name(), ex.params()));
    }

    @ExceptionHandler(DuplicateDdiValueException.class)
    public ResponseEntity<ApiError> handleDuplicateValue(DuplicateDdiValueException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ApiError(ex.getMessage(), ex.code().name(), ex.params()));
    }

    /** Réutilisation de variables (#1674) : groupe ou variables étrangers à la PI source. */
    @ExceptionHandler(InvalidReuseVariablesException.class)
    public ResponseEntity<ApiError> handleInvalidReuseVariables(InvalidReuseVariablesException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ApiError(ex.getMessage(), ex.code().name(), ex.params()));
    }

    /** Nouvelle période (#1672) : groupe, étude cible ou variables incohérents avec la PI source. */
    @ExceptionHandler(InvalidRolloverException.class)
    public ResponseEntity<ApiError> handleInvalidRollover(InvalidRolloverException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ApiError(ex.getMessage(), ex.code().name(), ex.params()));
    }

    /**
     * Paramètre de requête illisible ({@code dateMiseAJour} hors {@code AAAA-MM-JJ}, #1176) : erreur
     * du client, pas une panne. La valeur reçue n'est pas recopiée dans la réponse.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleArgumentTypeMismatch(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiError.of(HttpStatus.BAD_REQUEST, "Invalid value for parameter '" + ex.getName() + "'"));
    }

    /**
     * Colectica injoignable ou en erreur. Spring cherche aussi le type dans les causes : les accès
     * Colectica enveloppent souvent l'erreur du client HTTP dans une {@code RuntimeException}.
     */
    @ExceptionHandler({ResourceAccessException.class, HttpServerErrorException.class})
    public ResponseEntity<ApiError> handleColecticaUnavailable(Exception ex, HttpServletRequest request) {
        logger.error("Colectica unavailable on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ApiError(
                        "The DDI repository (Colectica) is unavailable. Please try again later.",
                        COLECTICA_UNAVAILABLE));
    }

    /**
     * Le Group ou la StudyUnit de l'instance n'expose pas le scheme sous lequel ranger ses objets :
     * ils sont créés en amont, le save n'en crée jamais à la volée.
     */
    @ExceptionHandler(MissingSchemeException.class)
    public ResponseEntity<ApiError> handleMissingScheme(MissingSchemeException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ApiError(ex.getMessage(), ex.code().name(), ex.params()));
    }
}
