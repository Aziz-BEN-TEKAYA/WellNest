package tn.esprit.ms2.aspect;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import tn.esprit.ms2.audit.AuditEntry;
import tn.esprit.ms2.audit.AuditService;
import tn.esprit.ms2.security.CurrentUser;

import java.lang.reflect.Method;
import java.time.Instant;

/**
 * Spring AOP - audit des modifications, sans toucher au code des services.
 *
 * Pointcut  : toute methode d'ecriture (create, update, delete, changeStatus, giveFeedback,
 *             assign..., unassign...) des services de tn.esprit.ms2.service.impl.
 * @AfterReturning  : l'operation a reussi -> trace "success" avec l'id de la ressource ;
 * @AfterThrowing   : l'operation a echoue (404, 409, 403...) -> trace "echec" avec le message.
 *
 * (Duree des methodes : PerformanceAspect ; trace des appels API : ApiCallTraceAspect.)
 *
 * @Order(HIGHEST_PRECEDENCE + 10) : cet aspect entoure la transaction (ordre par defaut LOWEST),
 * donc @AfterReturning s'execute apres le commit (une operation annulee n'est jamais tracee comme reussie).
 * (Pas HIGHEST_PRECEDENCE tout court : il doit rester apres ExposeInvocationInterceptor de Spring.)
 */
@Slf4j
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
public class AuditAspect {

    static final String SCHEDULER_THREAD_PREFIX = "ms2-job-";

    private final AuditService auditService;
    private final CurrentUser currentUser;

    @Pointcut("within(tn.esprit.ms2.service.impl..*)")
    void serviceLayer() {
    }

    @Pointcut("execution(* create*(..)) || execution(* update*(..)) || execution(* delete*(..))"
            + " || execution(* changeStatus(..)) || execution(* giveFeedback(..))"
            + " || execution(* assign*(..)) || execution(* unassign*(..))")
    void writeOperation() {
    }

    @AfterReturning(pointcut = "serviceLayer() && writeOperation()", returning = "result")
    public void success(JoinPoint joinPoint, Object result) {
        save(joinPoint, resourceId(joinPoint, result), true, null);
    }

    @AfterThrowing(pointcut = "serviceLayer() && writeOperation()", throwing = "error")
    public void failure(JoinPoint joinPoint, Exception error) {
        save(joinPoint, resourceId(joinPoint, null), false, error.getMessage());
    }

    private void save(JoinPoint joinPoint, Long resourceId, boolean success, String error) {
        AuditEntry entry = AuditEntry.builder()
                .occurredAt(Instant.now())
                .actor(actor())
                .action(joinPoint.getSignature().getName())
                .resource(resource(joinPoint))
                .resourceId(resourceId)
                .success(success)
                .error(error == null ? null : truncate(error))
                .build();
        try {
            auditService.record(entry);
        } catch (RuntimeException e) {
            // L'audit ne doit jamais faire echouer l'operation metier
            log.warn("Trace d'audit non enregistree ({} {}) : {}", entry.getAction(), entry.getResource(), e.getMessage());
        }
    }

    private String actor() {
        String id = currentUser.id();
        if (id != null) {
            return id;
        }
        return Thread.currentThread().getName().startsWith(SCHEDULER_THREAD_PREFIX) ? "tache-planifiee" : "anonyme";
    }

    /** MobilityAlertServiceImpl -> MobilityAlert */
    private static String resource(JoinPoint joinPoint) {
        return joinPoint.getTarget().getClass().getSimpleName().replace("ServiceImpl", "");
    }

    /** id de la reponse (record xxxResponse) ou, a defaut, premier parametre de type Long. */
    private static Long resourceId(JoinPoint joinPoint, Object result) {
        if (result != null) {
            try {
                Method id = result.getClass().getMethod("id");
                if (id.invoke(result) instanceof Long value) {
                    return value;
                }
            } catch (ReflectiveOperationException ignored) {
                // pas de methode id() : on passe aux parametres
            }
        }
        for (Object arg : joinPoint.getArgs()) {
            if (arg instanceof Long value) {
                return value;
            }
        }
        return null;
    }

    private static String truncate(String text) {
        return text.length() <= 500 ? text : text.substring(0, 497) + "...";
    }
}
