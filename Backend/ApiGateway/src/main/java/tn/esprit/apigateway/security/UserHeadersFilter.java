package tn.esprit.apigateway.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Identite de l'utilisateur transmise aux microservices, a partir du JWT verifie par la Gateway :
 *   X-User-Id    = sub du token (identifiant Keycloak, meme valeur que le userId des microservices)
 *   X-User-Roles = roles du realm (RETIREE, CAREGIVER, SPECIALIST, ADMIN), separes par des virgules
 *
 * Securite : quand la securite est active, les en-tetes X-User-* envoyes par le client sont SUPPRIMES
 * avant d'etre remplaces : personne ne peut se faire passer pour un autre senior en ecrivant l'en-tete.
 * Le JWT (Authorization: Bearer ...) est aussi transmis tel quel aux microservices.
 */
@Component
public class UserHeadersFilter implements GlobalFilter, Ordered {

    public static final String USER_ID = "X-User-Id";
    public static final String USER_ROLES = "X-User-Roles";
    private static final List<String> WELLNEST_ROLES = List.of("RETIREE", "CAREGIVER", "SPECIALIST", "ADMIN");

    private final boolean enabled;

    public UserHeadersFilter(@Value("${wellnest.security.enabled:true}") boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!enabled) {
            return chain.filter(exchange);
        }
        return ReactiveSecurityContextHolder.getContext()
                .map(context -> context.getAuthentication())
                .filter(JwtAuthenticationToken.class::isInstance)
                .cast(JwtAuthenticationToken.class)
                .map(auth -> withUser(exchange, auth.getToken().getSubject(), roles(auth.getToken().getClaimAsMap("realm_access"))))
                .defaultIfEmpty(withUser(exchange, null, null))
                .flatMap(chain::filter);
    }

    private ServerWebExchange withUser(ServerWebExchange exchange, String userId, String roles) {
        return exchange.mutate().request(request -> request.headers(headers -> {
            headers.remove(USER_ID);
            headers.remove(USER_ROLES);
            if (userId != null) {
                headers.set(USER_ID, userId);
                headers.set(USER_ROLES, roles);
            }
        })).build();
    }

    private static String roles(Map<String, Object> realmAccess) {
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return "";
        }
        return String.join(",", roles.stream().map(String::valueOf).filter(WELLNEST_ROLES::contains).toList());
    }

    /** Apres l'authentification, avant le routage vers le microservice. */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
