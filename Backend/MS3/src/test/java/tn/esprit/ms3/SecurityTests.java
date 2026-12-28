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
import tn.esprit.ms3.profile.Allergy;
import tn.esprit.ms3.profile.Profile;
import tn.esprit.ms3.profile.ProfileRepository;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Securite Keycloak de MS3 : un senior n'accede qu'a son propre profil de sante. */
@SpringBootTest(properties = "wellnest.security.enabled=true")
@AutoConfigureMockMvc
class SecurityTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProfileRepository repo;

    private Long myProfile;
    private Long otherProfile;
    private Long otherAllergy;

    @BeforeEach
    void profiles() {
        myProfile = repo.save(profile("moi")).getId();
        Profile other = profile("autre");
        Allergy allergy = new Allergy();
        allergy.setName("Arachide");
        allergy.setProfile(other);
        other.getAllergies().add(allergy);
        other = repo.save(other);
        otherProfile = other.getId();
        otherAllergy = other.getAllergies().get(0).getId();
    }

    @AfterEach
    void clean() {
        repo.deleteAll();
    }

    private static Profile profile(String userId) {
        Profile p = new Profile();
        p.setUserId(userId);
        return p;
    }

    private static RequestPostProcessor as(String subject, String role) {
        return jwt().jwt(j -> j.subject(subject)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    /** Aidant ou specialiste qui suit un senior (claim followed_user_id, attribue par l'administrateur). */
    private static RequestPostProcessor following(String subject, String role, String followed) {
        return jwt().jwt(j -> j.subject(subject).claim("followed_user_id", followed))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static RequestPostProcessor senior() {
        return as("moi", "RETIREE");
    }

    @Test
    void sansTokenRefuse() throws Exception {
        mvc.perform(get("/api/health/profiles/user/moi/allergies")).andExpect(status().isUnauthorized());
    }

    @Test
    void seniorLitSonProfil() throws Exception {
        mvc.perform(get("/api/health/profiles/user/moi/allergies").with(senior())).andExpect(status().isOk());
        mvc.perform(get("/api/health/profiles/user/moi/activity-clearance").with(senior())).andExpect(status().isOk());
        mvc.perform(get("/api/health/profiles/" + myProfile).with(senior())).andExpect(status().isOk());
    }

    @Test
    void seniorNeLitPasLeProfilDunAutre() throws Exception {
        mvc.perform(get("/api/health/profiles/user/autre/allergies").with(senior())).andExpect(status().isForbidden());
        mvc.perform(get("/api/health/profiles/" + otherProfile).with(senior())).andExpect(status().isForbidden());
        mvc.perform(get("/api/health/measurements").param("profileId", otherProfile.toString()).with(senior()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/health/profiles").with(senior())).andExpect(status().isForbidden());
    }

    @Test
    void seniorNeModifiePasLeProfilDunAutre() throws Exception {
        mvc.perform(post("/api/health/measurements").param("profileId", otherProfile.toString()).with(senior())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"WEIGHT\",\"value\":70}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/health/allergies/" + otherAllergy).with(senior())).andExpect(status().isForbidden());
        mvc.perform(post("/api/health/profiles").with(senior())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"userId\":\"autre\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void aidantEtSpecialisteAccedentAuProfilDuSenior() throws Exception {
        mvc.perform(get("/api/health/profiles/user/autre/allergies").with(following("aidant", "CAREGIVER", "autre")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/health/profiles").with(as("docteur", "SPECIALIST"))).andExpect(status().isOk());
    }

    @Test
    void aidantEtSpecialisteNAccedentPasAUnSeniorQuIlsNeSuiventPas() throws Exception {
        mvc.perform(get("/api/health/profiles/user/autre/allergies").with(following("aidant", "CAREGIVER", "moi")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/health/profiles/user/autre/allergies").with(following("docteur", "SPECIALIST", "moi")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/health/profiles/user/autre/allergies").with(as("aidant", "CAREGIVER")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/health/profiles/user/autre/allergies").with(as("admin", "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void exportReserveALIA() throws Exception {
        mvc.perform(get("/api/health/export/ai").with(senior())).andExpect(status().isForbidden());
        mvc.perform(get("/api/health/export/ai").with(as("ai-engine", "AI_ENGINE"))).andExpect(status().isOk());
        mvc.perform(get("/api/health/profiles/user/moi/allergies").with(as("ai-engine", "AI_ENGINE")))
                .andExpect(status().isForbidden());
    }
}
