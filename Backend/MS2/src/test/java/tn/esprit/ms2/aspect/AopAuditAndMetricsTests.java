package tn.esprit.ms2.aspect;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** AuditAspect (@AfterReturning / @AfterThrowing) et PerformanceAspect (@Around + Micrometer). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AopAuditAndMetricsTests {

    private static final String BASE = "/api/v1/activity";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private MeterRegistry meterRegistry;
    @Autowired
    private JsonMapper jsonMapper;

    private long createAlert() throws Exception {
        String json = mockMvc.perform(post(BASE + "/alerts").contentType(MediaType.APPLICATION_JSON).content("""
                        {"userId":"senior-aop","detectedOn":"2025-03-10","alertType":"STEP_DROP",
                         "baselineValue":5000,"observedValue":3000}"""))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return jsonMapper.readTree(json).get("id").asLong();
    }

    @Test
    void uneCreationReussieEstTraceeDansLeJournalDAudit() throws Exception {
        long id = createAlert();

        mockMvc.perform(get(BASE + "/audit").param("resource", "MobilityAlert").param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].action").value("create"))
                .andExpect(jsonPath("$[0].resourceId").value(id))
                .andExpect(jsonPath("$[0].success").value(true))
                .andExpect(jsonPath("$[0].actor").value("anonyme"));
    }

    @Test
    void unEchecEstTraceAvecSonMessage() throws Exception {
        mockMvc.perform(delete(BASE + "/alerts/987654")).andExpect(status().isNotFound());

        mockMvc.perform(get(BASE + "/audit").param("resource", "MobilityAlert").param("limit", "1"))
                .andExpect(jsonPath("$[0].action").value("delete"))
                .andExpect(jsonPath("$[0].resourceId").value(987654))
                .andExpect(jsonPath("$[0].success").value(false))
                .andExpect(jsonPath("$[0].error").value("Alerte introuvable (id = 987654)"));
        mockMvc.perform(get(BASE + "/audit/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.resource == 'MobilityAlert')].failures").isNotEmpty());
    }

    @Test
    void laDureeDesServicesEstPublieeDansLesMetriques() throws Exception {
        createAlert();

        Timer timer = meterRegistry.find(PerformanceAspect.METRIC)
                .tags("class", "MobilityAlertServiceImpl", "method", "create", "outcome", "success").timer();
        assertThat(timer).isNotNull();
        assertThat(timer.count()).isPositive();
    }

    @Test
    void lesLecturesNeSontPasAuditees() throws Exception {
        long id = createAlert();
        mockMvc.perform(get(BASE + "/alerts/" + id)).andExpect(status().isOk());

        mockMvc.perform(get(BASE + "/audit").param("resource", "MobilityAlert").param("limit", "1"))
                .andExpect(jsonPath("$[0].action").value("create"));
    }
}
