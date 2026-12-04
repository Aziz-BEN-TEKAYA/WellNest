package tn.esprit.ms5.exception;

import java.io.IOException;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.esprit.ms5.config.security.ApiErrorWriter;
import tn.esprit.ms5.controller.ActivityController;

/**
 * Erreurs de ActivityController UNIQUEMENT (assignableTypes) : T1 et T2 gardent GlobalExceptionHandler.
 * Priorite maximale pour passer avant le gestionnaire global sur ce controleur. Les erreurs non gerees
 * ici (validation, corps illisible, erreur inattendue...) retombent sur GlobalExceptionHandler, meme
 * format JSON (ApiErrorWriter).
 */
@RestControllerAdvice(assignableTypes = ActivityController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ActivityExceptionHandler {

    /** Les messages des AccessDeniedException de T3 sont deja en francais et specifiques a l'activite. */
    @ExceptionHandler(AccessDeniedException.class)
    public void handleAccessDenied(AccessDeniedException ex, HttpServletRequest request,
                                   HttpServletResponse response) throws IOException {
        reply(response, request, HttpStatus.FORBIDDEN, ex.getMessage());
    }

    /** Version obsolete detectee par Hibernate (deux modifications simultanees). */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public void handleOptimisticLock(OptimisticLockingFailureException ex, HttpServletRequest request,
                                     HttpServletResponse response) throws IOException {
        reply(response, request, HttpStatus.CONFLICT,
                "L'activite a ete modifiee par une autre operation. Rechargez-la puis recommencez");
    }

    @ExceptionHandler(ConflictException.class)
    public void handleConflict(ConflictException ex, HttpServletRequest request,
                               HttpServletResponse response) throws IOException {
        reply(response, request, HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public void handleNotFound(ResourceNotFoundException ex, HttpServletRequest request,
                               HttpServletResponse response) throws IOException {
        reply(response, request, HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(BadRequestException.class)
    public void handleBadRequest(BadRequestException ex, HttpServletRequest request,
                                 HttpServletResponse response) throws IOException {
        reply(response, request, HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    private static void reply(HttpServletResponse response, HttpServletRequest request,
                              HttpStatus status, String message) throws IOException {
        ApiErrorWriter.write(response, status.value(), status.getReasonPhrase(), message,
                request.getRequestURI());
    }
}