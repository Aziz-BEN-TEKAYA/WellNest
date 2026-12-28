package tn.esprit.ms3;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tn.esprit.ms3.audit.AccessLogRepository;
import tn.esprit.ms3.profile.Profile;
import tn.esprit.ms3.profile.ProfileRepository;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** AOP : chaque lecture de donnees de sante est journalisee, et le senior voit qui a consulte son dossier. */
@SpringBootTest(properties = "wellnest.security.enabled=true")
@AutoConfigureMockMvc
class AccessLogTests {

    @Autowired MockMvc mvc;
    @Autowired ProfileRepository repo;
    @Autowired AccessLogRepository logs;

    private Long fatimaProfile;

    @BeforeEach
    void setUp() {
        Profile p = new Profile();
        p.setUserId("fatima");
        fatimaProfile = repo.save(p).getId();
    }

    @AfterEach
    void clean() {
        logs.deleteAll();
        repo.deleteAll();
    }

    private static RequestPostProcessor as(String subject, String role) {
        return jwt().jwt(j -> j.subject(subject)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    /** Aidant ou specialiste qui suit un senior (claim followed_user_id, attribue par l'administrateur). */
    private static RequestPostProcessor following(String subject, String role, String followed) {
        return jwt().jwt(j -> j.subject(subject).claim("followed_user_id", followed))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void leSeniorVoitQuiAConsulteSonDossier() throws Exception {
        mvc.perform(get("/api/health/profiles/user/fatima/allergies").with(following("karim", "CAREGIVER", "fatima")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/health/measurements").param("profileId", fatimaProfile.toString())
                .with(following("docteur", "SPECIALIST", "fatima"))).andExpect(status().isOk());
        mvc.perform(get("/api/health/profiles/user/fatima/allergies").with(as("fatima", "RETIREE")))
                .andExpect(status().isOk());                             // ses propres lectures : pas listees

        mvc.perform(get("/api/health/profiles/user/fatima/access-log").with(as("fatima", "RETIREE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].actorId").value("docteur"))
                .andExpect(jsonPath("$[0].resource").value("Mesures"))
                .andExpect(jsonPath("$[1].actorRoles").value("CAREGIVER"))
                .andExpect(jsonPath("$[1].granted").value(true));
    }

    @Test
    void uneTentativeRefuseeEstAussiJournalisee() throws Exception {
        mvc.perform(get("/api/health/profiles/user/fatima/allergies").with(as("voisin", "RETIREE")))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/health/profiles/user/fatima/access-log").with(as("fatima", "RETIREE")))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].actorId").value("voisin"))
                .andExpect(jsonPath("$[0].granted").value(false));
        mvc.perform(get("/api/health/profiles/user/fatima/access-log").with(as("voisin", "RETIREE")))
                .andExpect(status().isForbidden());                     // le journal n'est lisible que par elle
        mvc.perform(get("/api/health/profiles/user/fatima/access-log").with(as("karim", "CAREGIVER")))
                .andExpect(status().isForbidden());                     // l'aidant non plus
    }
}
