package tn.esprit.ms4.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tn.esprit.ms4.controller.ApiConstants;

import java.util.Set;

/**
 * Regle d'acces : l'en-tete X-User-Id (le senior dont on lit ou ecrit les donnees) doit etre
 * le "sub" du token, sauf pour un aidant, un specialiste ou un admin. Les services filtrent ensuite
 * toujours par cet identifiant : une saisie d'un autre senior n'est jamais visible (404).
 * Quand wellnest.security.enabled=false, aucune verification n'est faite.
 */
@Component
public class UserAccessInterceptor implements HandlerInterceptor, WebMvcConfigurer {

    /** Aidant et specialiste : seulement le senior qu'ils suivent (claim followed_user_id). Admin : tout senior. */
    private static final Set<String> SUPPORT_ROLES = Set.of("ROLE_" + Roles.CAREGIVER, "ROLE_" + Roles.SPECIALIST);
    static final String FOLLOWED_CLAIM = "followed_user_id";

    private final boolean enabled;

    public UserAccessInterceptor(@Value("${wellnest.security.enabled:false}") boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this)
                .addPathPatterns(ApiConstants.BASE_PATH + "/**")
                .excludePathPatterns(ApiConstants.BASE_PATH + "/export/**");   // tous les seniors : pas de X-User-Id
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String userId = request.getHeader(ApiConstants.USER_HEADER);
        if (!enabled || userId == null) {
            return true;                                  // en-tete absent : le controleur repond 400
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt
                && (jwt.getToken().getSubject().equals(userId)
                || jwt.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + Roles.ADMIN))
                || (userId.equals(jwt.getToken().getClaimAsString(FOLLOWED_CLAIM))
                    && jwt.getAuthorities().stream().anyMatch(a -> SUPPORT_ROLES.contains(a.getAuthority()))))) {
            return true;
        }
        throw new AccessDeniedException("Vous ne pouvez acceder qu'a vos propres donnees de sommeil et d'humeur");
    }
}
