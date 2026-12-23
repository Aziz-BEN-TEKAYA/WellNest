package tn.esprit.ms1;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "wellnest.security.enabled=true")
@AutoConfigureMockMvc
class SecurityTests {

    @Autowired
    private MockMvc mvc;

    private RequestPostProcessor senior() {
        return jwt().jwt(j -> j.subject("moi")).authorities(new SimpleGrantedAuthority("ROLE_RETIREE"));
    }

    @Test
    void sansTokenRefuse() throws Exception {
        mvc.perform(get("/api/nutrition/meals?userId=moi")).andExpect(status().isUnauthorized());
    }

    @Test
    void seniorLitSesDonnees() throws Exception {
        mvc.perform(get("/api/nutrition/meals?userId=moi").with(senior())).andExpect(status().isOk());
    }

    @Test
    void seniorNeLitPasCellesDesAutres() throws Exception {
        mvc.perform(get("/api/nutrition/meals?userId=autre").with(senior())).andExpect(status().isForbidden());
        mvc.perform(get("/api/nutrition/meals").with(senior())).andExpect(status().isForbidden());
        mvc.perform(get("/api/nutrition/export/ai").with(senior())).andExpect(status().isForbidden());
    }
}
