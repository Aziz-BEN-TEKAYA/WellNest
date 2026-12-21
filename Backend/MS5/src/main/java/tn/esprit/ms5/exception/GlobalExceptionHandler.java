package tn.esprit.ms5.exception;

import java.io.IOException;
import java.util.Arrays;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.esprit.ms5.config.security.ApiErrorWriter;

/**
 * Transforme les exceptions des controllers en erreurs JSON au format unique de MS5
 * (timestamp, status, error, message, path), via ApiErrorWriter.
 * Les 401 restent geres par la couche securite. Aucun detail technique (SQL, classe, pile
 * d'appels) n'est jamais renvoye au client : il est seulement ecrit dans les logs du serveur.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public void handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request,
                                 HttpServletResponse response) throws IOException {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + " : " + error.getDefaultMessage())
                .distinct()
                .sorted()
                .collect(Collectors.joining(" ; "));
        reply(response, request, HttpStatus.BAD_REQUEST, message.isBlank() ? "Donnees invalides" : message);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public void handleUnreadableBody(HttpMessageNotReadableException ex, HttpServletRequest request,
                                     HttpServletResponse response) throws IOException {
        reply(response, request, HttpStatus.BAD_REQUEST,
                "Corps de requete absent, illisible ou contenant une valeur non reconnue");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public void handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request,
                                   HttpServletResponse response) throws IOException {
        String message = "Valeur invalide pour le parametre '" + ex.getName() + "'";
        Class<?> required = ex.getRequiredType();
        if (required != null && required.isEnum()) {
            message += ". Valeurs acceptees : " + Arrays.stream(required.getEnumConstants())
                    .map(Object::toString).collect(Collectors.joining(", "));
        }
        reply(response, request, HttpStatus.BAD_REQUEST, message);
    }

    /** Regle metier de donnees incoherentes (date dans le passe, periode inversee...). */
    @ExceptionHandler(BadRequestException.class)
    public void handleBadRequest(BadRequestException ex, HttpServletRequest request,
                                 HttpServletResponse response) throws IOException {
        reply(response, request, HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public void handleAccessDenied(AccessDeniedException ex, HttpServletRequest request,
                                   HttpServletResponse response) throws IOException {
        reply(response, request, HttpStatus.FORBIDDEN, "Acces refuse : operation reservee aux retraites");
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public void handleNotFound(ResourceNotFoundException ex, HttpServletRequest request,
                               HttpServletResponse response) throws IOException {
        reply(response, request, HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(ConflictException.class)
    public void handleConflict(ConflictException ex, HttpServletRequest request,
                               HttpServletResponse response) throws IOException {
        reply(response, request, HttpStatus.CONFLICT, ex.getMessage());
    }

    /**
     * Filet de securite. Les erreurs HTTP de Spring MVC (chemin inconnu 404, methode non prevue 405,
     * type de contenu 415...) gardent leur code avec un message generique ; tout le reste devient
     * un 500 sans detail.
     */
    @ExceptionHandler(Exception.class)
    public void handleUnexpected(Exception ex, HttpServletRequest request,
                                 HttpServletResponse response) throws IOException {
        if (ex instanceof ErrorResponse errorResponse) {
            HttpStatus status = HttpStatus.resolve(errorResponse.getStatusCode().value());
            if (status != null && status.is4xxClientError()) {
                reply(response, request, status, genericMessage(status));
                return;
            }
        }
        log.error("Erreur inattendue sur {} {}", request.getMethod(), request.getRequestURI(), ex);
        reply(response, request, HttpStatus.INTERNAL_SERVER_ERROR,
                "Une erreur interne est survenue. Veuillez reessayer plus tard.");
    }

    private static String genericMessage(HttpStatus status) {
        return switch (status) {
            case NOT_FOUND -> "Ressource introuvable";
            case METHOD_NOT_ALLOWED -> "Methode HTTP non autorisee pour cette ressource";
            case UNSUPPORTED_MEDIA_TYPE -> "Type de contenu non pris en charge";
            case NOT_ACCEPTABLE -> "Format de reponse demande non disponible";
            default -> "Requete invalide";
        };
    }

    private static void reply(HttpServletResponse response, HttpServletRequest request,
                              HttpStatus status, String message) throws IOException {
        ApiErrorWriter.write(response, status.value(), status.getReasonPhrase(), message,
                request.getRequestURI());
    }
}