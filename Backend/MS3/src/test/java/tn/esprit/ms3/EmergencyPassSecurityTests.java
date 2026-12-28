package tn.esprit.ms3;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.esprit.ms3.profile.Profile;
import tn.esprit.ms3.profile.ProfileRepository;
import tn.esprit.ms3.repository.EmergencyPassRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Passeport d'urgence : prive pour son proprietaire, lien du QR code public et reduit a l'essentiel. */
@SpringBootTest(properties = "wellnest.security.enabled=true")
@AutoConfigureMockMvc
class EmergencyPassSecurityTests {

    private static final String PASS = """
            {"bloodType":"O+","allergies":"Pénicilline","treatments":"Metformine 850 mg",
             "emergencyContactName":"Karim","emergencyContactPhone":"+216 20 000 000","active":true}""";

    @Autowired MockMvc mvc;
    @Autowired ProfileRepository profiles;
    @Autowired EmergencyPassRepository passes;

    private Long fatimaProfile;

    @BeforeEach
    void setUp() {
        Profile p = new Profile();
        p.setUserId("fatima");
        fatimaProfile = profiles.save(p).getId();
    }

    @AfterEach
    void clean() {
        passes.deleteAll();
        profiles.deleteAll();
    }

    private static RequestPostProcessor as(String subject, String role) {
        return jwt().jwt(j -> j.subject(subject)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    /** Aidant ou specialiste qui suit un senior (claim followed_user_id, attribue par l'administrateur). */
    private static RequestPostProcessor following(String subject, String role, String followed) {
        return jwt().jwt(j -> j.subject(subject).claim("followed_user_id", followed))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private String url() {
        return "/api/health/profiles/" + fatimaProfile + "/emergency-pass";
    }

    private String createPass() throws Exception {
        mvc.perform(put(url()).with(as("fatima", "RETIREE")).contentType(MediaType.APPLICATION_JSON).content(PASS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shareToken").isNotEmpty());
        return passes.findByProfileId(fatimaProfile).orElseThrow().getShareToken();
    }

    @Test
    void leLienDuQrCodeEstPublicEtNeMontreQueLEssentiel() throws Exception {
        String token = createPass();
        assertThat(token).hasSize(64);

        mvc.perform(get("/api/health/emergency-pass/" + token))                    // sans jeton
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bloodType").value("O+"))
                .andExpect(jsonPath("$.emergencyContactPhone").value("+216 20 000 000"))
                .andExpect(jsonPath("$.profileId").doesNotExist())
                .andExpect(jsonPath("$.shareToken").doesNotExist())
                .andExpect(jsonPath("$.id").doesNotExist());

        mvc.perform(get("/api/health/emergency-pass/jeton-inconnu")).andExpect(status().isNotFound());
    }

    @Test
    void lePasseportPriveDemandeUneConnexion() throws Exception {
        mvc.perform(get(url())).andExpect(status().isUnauthorized());
        mvc.perform(put(url()).contentType(MediaType.APPLICATION_JSON).content(PASS)).andExpect(status().isUnauthorized());
    }

    @Test
    void unAutreRetraiteNePeutNiLireNiModifierLePasseport() throws Exception {
        createPass();
        mvc.perform(get(url()).with(as("voisin", "RETIREE"))).andExpect(status().isForbidden());
        mvc.perform(put(url()).with(as("voisin", "RETIREE")).contentType(MediaType.APPLICATION_JSON).content(PASS))
                .andExpect(status().isForbidden());
        mvc.perform(post(url() + "/rotate-token").with(as("voisin", "RETIREE"))).andExpect(status().isForbidden());

        mvc.perform(get(url()).with(following("karim", "CAREGIVER", "fatima"))).andExpect(status().isOk());   // son aidant
        mvc.perform(get(url()).with(following("karim", "CAREGIVER", "mongi"))).andExpect(status().isForbidden());
    }

    @Test
    void changerLeLienRendLAncienInvalide() throws Exception {
        String old = createPass();
        mvc.perform(post(url() + "/rotate-token").with(as("fatima", "RETIREE"))).andExpect(status().isOk());

        mvc.perform(get("/api/health/emergency-pass/" + old)).andExpect(status().isNotFound());
    }

    @Test
    void desDonneesInvalidesSontRefusees() throws Exception {
        mvc.perform(put(url()).with(as("fatima", "RETIREE")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bloodType\":\"Z9\",\"active\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.bloodType").exists());
    }
}
