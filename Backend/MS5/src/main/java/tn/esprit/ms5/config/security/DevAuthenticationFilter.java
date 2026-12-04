package tn.esprit.ms5.config.security;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * PROFIL DEV UNIQUEMENT : simule un utilisateur Keycloak a partir d'en-tetes HTTP.
 *
 *   X-Dev-User-Id    obligatoire  (ex. retiree-1)
 *   X-Dev-Role       obligatoire  (RETIREE | CAREGIVER | SPECIALIST | ADMIN)
 *   X-Dev-User-Name  facultatif   (par defaut = X-Dev-User-Id)
 *
 * Aucun en-tete -> requete anonyme (donc 401 sur les routes protegees).
 * Un seul des deux en-tetes obligatoires, ou un role inconnu -> 400.
 *
 * Cette classe n'est PAS un @Component : elle n'est creee que par DevSecurityConfig, qui n'existe
 * que sous le profil dev. Hors profil dev, ces en-tetes sont ignores (teste dans ProdSecurityTests).
 *
 * Utiliser des noms ASCII (sans accents) dans X-Dev-User-Name : Tomcat decode les en-tetes en
 * ISO-8859-1, un "e" accentue serait deforme.
 */
public class DevAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER_USER_ID = "X-Dev-User-Id";
    public static final String HEADER_ROLE = "X-Dev-Role";
    public static final String HEADER_USER_NAME = "X-Dev-User-Name";

    private static final int MAX_LENGTH = 100;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String userId = request.getHeader(HEADER_USER_ID);
        String roleText = request.getHeader(HEADER_ROLE);

        if (userId == null && roleText == null) {
            filterChain.doFilter(request, response);
            return;
        }
        if (!StringUtils.hasText(userId) || !StringUtils.hasText(roleText)) {
            bad(request, response, "Les en-tetes " + HEADER_USER_ID + " et " + HEADER_ROLE + " sont requis ensemble");
            return;
        }
        Optional<SecurityRole> role = SecurityRole.from(roleText);
        if (role.isEmpty()) {
            bad(request, response, "Role inconnu dans " + HEADER_ROLE
                    + " (valeurs : RETIREE, CAREGIVER, SPECIALIST, ADMIN)");
            return;
        }
        String name = request.getHeader(HEADER_USER_NAME);
        String id = userId.trim();
        String displayName = StringUtils.hasText(name) ? name.trim() : id;
        if (id.length() > MAX_LENGTH || displayName.length() > MAX_LENGTH) {
            bad(request, response, "Valeur d'en-tete trop longue (" + MAX_LENGTH + " caracteres maximum)");
            return;
        }

        CurrentUser currentUser = new CurrentUser(id, displayName, role.get());
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                currentUser, null, List.of(new SimpleGrantedAuthority("ROLE_" + role.get().name())));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        try {
            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private static void bad(HttpServletRequest request, HttpServletResponse response, String message)
            throws IOException {
        ApiErrorWriter.write(response, 400, "Bad Request", message, request.getRequestURI());
    }
}
