package tn.esprit.ms2.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms2.client.HealthClearance;
import tn.esprit.ms2.client.HealthProfileClient;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Securite Keycloak de MS2 (wellnest.security.enabled=true) : les tokens sont simules avec jwt()
 * (sub + realm_access.roles, comme ceux du realm "wellnest").
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = "wellnest.security.enabled=true")
class SecurityTests {

    private static final String BASE = "/api/v1/activity";
    private static final String SENIOR = "6f1c2a3e-0001-4a1b-9c1d-000000000001";
    private static final String AUTRE_SENIOR = "6f1c2a3e-0009-4a1b-9c1d-000000000009";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HealthProfileClient healthProfileClient;

    private static RequestPostProcessor user(String sub, String role) {
        return jwt().jwt(j -> j.subject(sub).claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    /** Aidant ou specialiste qui suit un senior (claim followed_user_id, attribue par l'administrateur). */
    private static RequestPostProcessor following(String sub, String role, String followed) {
        return jwt().jwt(j -> j.subject(sub).claim("realm_access", Map.of("roles", List.of(role)))
                        .claim("followed_user_id", followed))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void sansTokenAccesRefuse() throws Exception {
        mockMvc.perform(get(BASE + "/categories")).andExpect(status().isUnauthorized());
    }

    @Test
    void swaggerEtSanteRestentPublics() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void seulLAdminModifieLesReferentiels() throws Exception {
        String body = "{\"name\": \"Danse\", \"defaultIntensity\": \"MODERATE\"}";
        mockMvc.perform(get(BASE + "/categories").with(user(SENIOR, "RETIREE"))).andExpect(status().isOk());
        mockMvc.perform(post(BASE + "/categories").with(user(SENIOR, "RETIREE"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mockMvc.perform(post(BASE + "/categories").with(user("admin", "ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isCreated());
    }

    @Test
    void unSeniorNeVoitQueSesPropresDonnees() throws Exception {
        mockMvc.perform(get(BASE + "/sessions").param("userId", SENIOR).with(user(SENIOR, "RETIREE")))
                .andExpect(status().isOk());
        mockMvc.perform(get(BASE + "/sessions").param("userId", AUTRE_SENIOR).with(user(SENIOR, "RETIREE")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Vous ne pouvez acceder qu'a vos propres donnees"));
        mockMvc.perform(get(BASE + "/sessions/stats/by-category").param("userId", AUTRE_SENIOR)
                        .with(user(SENIOR, "RETIREE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void unSeniorNePeutPasEcrireAuNomDUnAutre() throws Exception {
        String session = """
                {"userId": "%s", "activityTypeId": 1, "startTime": "2026-12-10T09:00:00", "durationMinutes": 30}
                """;
        mockMvc.perform(post(BASE + "/sessions").with(user(SENIOR, "RETIREE"))
                        .contentType(MediaType.APPLICATION_JSON).content(session.formatted(AUTRE_SENIOR)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(BASE + "/sessions").with(user(SENIOR, "RETIREE"))
                        .contentType(MediaType.APPLICATION_JSON).content(session.formatted(SENIOR)))
                .andExpect(status().isCreated());
    }

    @Test
    void seulUnSpecialistePoseUneConsigneProfessionnelle() throws Exception {
        String restriction = """
                {"userId": "%s", "maxIntensity": "LOW", "origin": "%s", "notes": "Reprise apres chute"}
                """;
        mockMvc.perform(post(BASE + "/restrictions").with(user(SENIOR, "RETIREE"))
                        .contentType(MediaType.APPLICATION_JSON).content(restriction.formatted(SENIOR, "PROFESSIONAL")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(BASE + "/restrictions").with(user(SENIOR, "RETIREE"))
                        .contentType(MediaType.APPLICATION_JSON).content(restriction.formatted(SENIOR, "PERSONAL")))
                .andExpect(status().isCreated());
        mockMvc.perform(post(BASE + "/restrictions").with(following("specialiste", "SPECIALIST", SENIOR))
                        .contentType(MediaType.APPLICATION_JSON).content(restriction.formatted(SENIOR, "PROFESSIONAL")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.origin").value("PROFESSIONAL"));
    }

    @Test
    void leJournalDAuditEstReserveALAdministrateur() throws Exception {
        mockMvc.perform(get(BASE + "/audit").with(user(SENIOR, "RETIREE"))).andExpect(status().isForbidden());
        mockMvc.perform(get(BASE + "/audit").with(user("specialiste", "SPECIALIST"))).andExpect(status().isForbidden());
        mockMvc.perform(get(BASE + "/audit").with(user("admin", "ADMIN"))).andExpect(status().isOk());
    }

    @Test
    void lExportEstReserveAuCompteTechniqueDeLAiEngine() throws Exception {
        mockMvc.perform(get(BASE + "/export/ai")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(BASE + "/export/ai").with(user(SENIOR, "RETIREE"))).andExpect(status().isForbidden());
        mockMvc.perform(get(BASE + "/export/ai").with(user("aidant", "CAREGIVER"))).andExpect(status().isForbidden());
        mockMvc.perform(get(BASE + "/export/ai").with(user("ai-engine", "AI_ENGINE"))).andExpect(status().isOk());
        // Le compte technique ne peut rien faire d'autre
        mockMvc.perform(get(BASE + "/categories").with(user("ai-engine", "AI_ENGINE"))).andExpect(status().isForbidden());
        mockMvc.perform(get(BASE + "/sessions/1").with(user("ai-engine", "AI_ENGINE"))).andExpect(status().isForbidden());
    }

    @Test
    void lAidantConsulteLesRecommandationsDuSenior() throws Exception {
        when(healthProfileClient.getActivityClearance(anyString()))
                .thenAnswer(inv -> new HealthClearance(inv.getArgument(0), HealthClearance.STABLE, List.of()));
        mockMvc.perform(get(BASE + "/recommendations/daily").param("userId", SENIOR)
                        .with(following("aidant", "CAREGIVER", SENIOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(SENIOR));
    }

    @Test
    void lAidantNeConsultePasUnSeniorQuIlNeSuitPas() throws Exception {
        mockMvc.perform(get(BASE + "/daily").param("userId", "un-autre-senior")
                        .with(following("aidant", "CAREGIVER", SENIOR)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(BASE + "/daily").param("userId", SENIOR).with(user("aidant", "CAREGIVER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(BASE + "/restrictions").with(following("specialiste", "SPECIALIST", "un-autre-senior"))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"userId": "%s", "maxIntensity": "LOW", "origin": "PROFESSIONAL", "notes": "Reprise"}
                                """.formatted(SENIOR)))
                .andExpect(status().isForbidden());
    }
}
