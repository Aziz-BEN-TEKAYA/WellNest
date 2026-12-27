package tn.esprit.ms6;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Sécurité de MS6 : 401 sans token, 403 mauvais rôle, accès autorisé avec le bon rôle. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "wellnest.security.enabled=true",
        "eureka.client.enabled=false",
        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:8180/realms/wellnest/protocol/openid-connect/certs"
})
class SecurityTests {

    private static final String SENIOR = "6f1c2a3e-0001-4a1b-9c1d-000000000001";
    private static final String ADMIN = "6f1c2a3e-0005-4a1b-9c1d-000000000005";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void sansToken_retourne401() throws Exception {
        mockMvc.perform(get("/api/v1/store/products"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void senior_peutLireLeCatalogue() throws Exception {
        mockMvc.perform(get("/api/v1/store/products")
                        .with(jwt().jwt(j -> j.subject(SENIOR))
                                .authorities(new SimpleGrantedAuthority("ROLE_RETIREE"))))
                .andExpect(status().isOk());
    }

    @Test
    void senior_nePeutPasCreerUnProduit_403() throws Exception {
        mockMvc.perform(post("/api/v1/store/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .with(jwt().jwt(j -> j.subject(SENIOR))
                                .authorities(new SimpleGrantedAuthority("ROLE_RETIREE"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_estAutoriseAcreerUnProduit() throws Exception {
        // Corps vide : la sécurité laisse passer, c'est la validation qui répond 400 (donc ni 401 ni 403).
        mockMvc.perform(post("/api/v1/store/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .with(jwt().jwt(j -> j.subject(ADMIN))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void statistiques_sansToken_retourne401() throws Exception {
        mockMvc.perform(get("/api/v1/store/admin/stats"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void statistiques_senior_retourne403() throws Exception {
        mockMvc.perform(get("/api/v1/store/admin/stats")
                        .with(jwt().jwt(j -> j.subject(SENIOR))
                                .authorities(new SimpleGrantedAuthority("ROLE_RETIREE"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void statistiques_admin_retourne200() throws Exception {
        mockMvc.perform(get("/api/v1/store/admin/stats")
                        .with(jwt().jwt(j -> j.subject(ADMIN))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }

    @Test
    void exportIa_compteTechnique_retourne200() throws Exception {
        mockMvc.perform(get("/api/v1/store/export/ai")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AI_ENGINE"))))
                .andExpect(status().isOk());
    }

    @Test
    void exportIa_senior_retourne403() throws Exception {
        mockMvc.perform(get("/api/v1/store/export/ai")
                        .with(jwt().jwt(j -> j.subject(SENIOR))
                                .authorities(new SimpleGrantedAuthority("ROLE_RETIREE"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void commandes_compteTechnique_retourne403() throws Exception {
        mockMvc.perform(get("/api/v1/store/orders")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_AI_ENGINE"))))
                .andExpect(status().isForbidden());
    }
}