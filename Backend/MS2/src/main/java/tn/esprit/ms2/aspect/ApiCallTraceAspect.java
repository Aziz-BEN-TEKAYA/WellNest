package tn.esprit.ms2.aspect;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.After;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;
import tn.esprit.ms2.security.CurrentUser;

/**
 * Spring AOP - @Before / @After sur les controleurs REST : trace de chaque appel d'API
 * (qui appelle quelle operation). Niveau DEBUG : a activer sans redemarrer avec
 * POST /actuator/loggers/tn.esprit.ms2.aspect {"configuredLevel":"DEBUG"}.
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class ApiCallTraceAspect {

    private final CurrentUser currentUser;

    @Before("within(tn.esprit.ms2.controller..*)")
    public void beforeCall(JoinPoint joinPoint) {
        if (log.isDebugEnabled()) {
            String user = currentUser.id();
            log.debug("-> {} appele par {}", joinPoint.getSignature().toShortString(), user != null ? user : "anonyme");
        }
    }

    @After("within(tn.esprit.ms2.controller..*)")
    public void afterCall(JoinPoint joinPoint) {
        log.debug("<- {} termine", joinPoint.getSignature().toShortString());
    }
}
