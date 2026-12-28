package tn.esprit.ms4.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Securite activee : token obligatoire et X-User-Id limite au senior lui-meme (sauf aidant, specialiste, admin). */
@SpringBootTest(properties = "wellnest.security.enabled=true")
@AutoConfigureMockMvc
@Transactional
class SecurityTest {

    private static final String MOODS = "/api/v1/sleep-wellness/mood-entries";

    @Autowired
    private MockMvc mvc;

    private static RequestPostProcessor as(String subject, String role) {
        return jwt().jwt(j -> j.subject(subject)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    /** Aidant ou specialiste qui suit un senior (claim followed_user_id, attribue par l'administrateur). */
    private static RequestPostProcessor following(String subject, String role, String followed) {
        return jwt().jwt(j -> j.subject(subject).claim("followed_user_id", followed))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void sansTokenRefuse() throws Exception {
        mvc.perform(get(MOODS).header("X-User-Id", "fatima")).andExpect(status().isUnauthorized());
    }

    @Test
    void leSeniorAccedeASesDonnees() throws Exception {
        mvc.perform(post(MOODS).header("X-User-Id", "fatima").with(as("fatima", "RETIREE"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"moodLevel\":\"GOOD\"}"))
                .andExpect(status().isCreated());
        mvc.perform(get(MOODS).header("X-User-Id", "fatima").with(as("fatima", "RETIREE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void unAutreSeniorNePeutPasSeFairePasserPourElle() throws Exception {
        mvc.perform(get(MOODS).header("X-User-Id", "fatima").with(as("voisin", "RETIREE")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail", containsString("vos propres donnees")));
        mvc.perform(post(MOODS).header("X-User-Id", "fatima").with(as("voisin", "RETIREE"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"moodLevel\":\"BAD\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void lAidantConsulteLesDonneesDuSenior() throws Exception {
        mvc.perform(get(MOODS).header("X-User-Id", "fatima").with(following("karim", "CAREGIVER", "fatima")))
                .andExpect(status().isOk());
    }

    @Test
    void lAidantNeConsultePasUnSeniorQuIlNeSuitPas() throws Exception {
        mvc.perform(get(MOODS).header("X-User-Id", "mongi").with(following("karim", "CAREGIVER", "fatima")))
                .andExpect(status().isForbidden());
        mvc.perform(get(MOODS).header("X-User-Id", "fatima").with(as("karim", "CAREGIVER")))
                .andExpect(status().isForbidden());
        mvc.perform(get(MOODS).header("X-User-Id", "mongi").with(as("admin", "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void unTokenSansRoleWellnestEstRefuse() throws Exception {
        mvc.perform(get(MOODS).header("X-User-Id", "fatima").with(jwt().jwt(j -> j.subject("fatima"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void lExportEstReserveALAiEngineEtALAdmin() throws Exception {
        String export = "/api/v1/sleep-wellness/export/ai";
        mvc.perform(get(export)).andExpect(status().isUnauthorized());
        mvc.perform(get(export).with(as("fatima", "RETIREE"))).andExpect(status().isForbidden());
        mvc.perform(get(export).with(as("karim", "CAREGIVER"))).andExpect(status().isForbidden());
        mvc.perform(get(export).with(as("ai-engine", "AI_ENGINE"))).andExpect(status().isOk());
        mvc.perform(get(export).with(as("admin", "ADMIN"))).andExpect(status().isOk());
        // le compte technique ne lit rien d'autre
        mvc.perform(get(MOODS).header("X-User-Id", "fatima").with(as("ai-engine", "AI_ENGINE")))
                .andExpect(status().isForbidden());
    }
}
