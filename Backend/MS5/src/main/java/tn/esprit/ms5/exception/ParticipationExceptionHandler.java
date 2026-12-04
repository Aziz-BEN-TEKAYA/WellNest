package tn.esprit.ms5.exception;

import java.io.IOException;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tn.esprit.ms5.config.security.ApiErrorWriter;
import tn.esprit.ms5.controller.ParticipationController;
import tn.esprit.ms5.controller.ReviewController;

/**
 * Erreurs de ParticipationController et ReviewController UNIQUEMENT (T1, T2 et T3 gardent leurs gestionnaires).
 * Ce qui n'est pas gere ici (validation, corps illisible...) retombe sur GlobalExceptionHandler.
 */
@RestControllerAdvice(assignableTypes = {ParticipationController.class, ReviewController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ParticipationExceptionHandler {

    @ExceptionHandler(AccessDeniedException.class)
    public void handleAccessDenied(AccessDeniedException ex, HttpServletRequest request,
                                   HttpServletResponse response) throws IOException {
        reply(response, request, HttpStatus.FORBIDDEN, ex.getMessage());
    }

    /** Deux operations simultanees sur la meme participation (verrouillage optimiste). */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public void handleOptimisticLock(OptimisticLockingFailureException ex, HttpServletRequest request,
                                     HttpServletResponse response) throws IOException {
        reply(response, request, HttpStatus.CONFLICT,
                "Cette ressource a ete modifiee par une autre operation. Rechargez-la puis recommencez");
    }

    /** Verrou de l'activite non obtenu a temps (forte concurrence) : reessayer. */
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public void handlePessimisticLock(PessimisticLockingFailureException ex, HttpServletRequest request,
                                      HttpServletResponse response) throws IOException {
        reply(response, request, HttpStatus.CONFLICT, "Une autre operation est en cours sur cette activite. Reessayez");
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
        ApiErrorWriter.write(response, status.value(), status.getReasonPhrase(), message, request.getRequestURI());
    }
}