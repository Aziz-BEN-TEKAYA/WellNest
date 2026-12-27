package tn.esprit.ms4.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Roles lus dans le token Keycloak : AI_ENGINE est garde, les roles techniques de Keycloak sont ignores. */
class RealmRolesTest {

    @Test
    void gardeLeCompteTechniqueDeLAiEngine() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none")
                .claim("realm_access", Map.of("roles", List.of("AI_ENGINE", "RETIREE", "offline_access"))).build();

        assertThat(SecurityConfig.realmRoles(jwt)).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_AI_ENGINE", "ROLE_RETIREE");
    }
}
