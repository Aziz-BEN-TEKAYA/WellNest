package tn.esprit.ms3.audit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import tn.esprit.ms3.profile.Profile;
import tn.esprit.ms3.profile.ProfileRepository;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

/**
 * AOP : journal des acces aux donnees de sante. Chaque methode @AuditedRead est enregistree
 * (qui, quoi, quand), y compris les tentatives refusees (403). Le senior peut ensuite voir
 * qui a consulte son dossier : GET /api/health/profiles/user/{userId}/access-log.
 * Le journal ne doit jamais bloquer la requete : une erreur d'ecriture est seulement loguee.
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class HealthAccessAuditAspect {

    private final AccessLogRepository logs;
    private final ProfileRepository profiles;

    @Around("@annotation(audited)")
    public Object record(ProceedingJoinPoint pjp, AuditedRead audited) throws Throwable {
        String target = targetUserId(pjp);
        try {
            Object result = pjp.proceed();
            save(target, audited.value(), true);
            return result;
        } catch (AccessDeniedException denied) {
            save(target, audited.value(), false);
            throw denied;
        }
    }

    /** userId du senior concerne, lu dans les parametres "userId", "profileId" ou "id". */
    private String targetUserId(ProceedingJoinPoint pjp) {
        String[] names = ((MethodSignature) pjp.getSignature()).getParameterNames();
        Object[] args = pjp.getArgs();
        for (int i = 0; i < names.length; i++) {
            if ("userId".equals(names[i]) && args[i] instanceof String userId) {
                return userId;
            }
            if (("profileId".equals(names[i]) || "id".equals(names[i])) && args[i] instanceof Long profileId) {
                return profiles.findById(profileId).map(Profile::getUserId).orElse(null);
            }
        }
        return null;
    }

    private void save(String target, String resource, boolean granted) {
        if (target == null) {
            return;                                     // profil inconnu : le service repond 404
        }
        try {
            AccessLog entry = new AccessLog();
            entry.setTargetUserId(target);
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            entry.setActorId(auth instanceof JwtAuthenticationToken jwt ? jwt.getToken().getSubject() : "anonyme");
            entry.setActorRoles(auth == null ? "" : auth.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .filter(a -> a.startsWith("ROLE_"))
                    .map(a -> a.substring(5))
                    .collect(Collectors.joining(",")));
            entry.setResource(resource);
            entry.setGranted(granted);
            entry.setAccessedAt(LocalDateTime.now());
            logs.save(entry);
        } catch (RuntimeException e) {
            log.warn("Journal d'acces non enregistre : {}", e.getMessage());
        }
    }
}
