package tn.esprit.ms2.controller;

import feign.FeignException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms2.client.HealthClearance;
import tn.esprit.ms2.client.HealthProfileClient;
import tn.esprit.ms2.client.HealthProfileClientFallbackFactory;
import tn.esprit.ms2.event.PoorNightDetectedEvent;
import tn.esprit.ms2.service.SleepRecoveryService;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * « Activites recommandees du jour » : Health Profile (Feign) est simule,
 * l'evenement Kafka de Sleep & Wellness est injecte directement dans le service qui le traite.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DailyRecommendationTests {

    private static final String URL = "/api/v1/activity/recommendations/daily";
    private static final LocalDate DAY = LocalDate.of(2026, 12, 14);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SleepRecoveryService sleepRecoveryService;

    @MockitoBean
    private HealthProfileClient healthProfileClient;

    private void health(String status, String... reasons) {
        when(healthProfileClient.getActivityClearance(anyString()))
                .thenAnswer(inv -> new HealthClearance(inv.getArgument(0), status, List.of(reasons)));
    }

    @Test
    void sansAucuneLimiteToutesLesActivitesAdapteesSontProposees() throws Exception {
        health(HealthClearance.STABLE);

        mockMvc.perform(get(URL).param("userId", "senior-ok").param("date", DAY.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxIntensity").value("HIGH"))
                .andExpect(jsonPath("$.healthStatus").value("STABLE"))
                .andExpect(jsonPath("$.reasons", hasSize(0)))
                .andExpect(jsonPath("$.activities", hasSize(13)))
                .andExpect(jsonPath("$.activities[*].reviewCount", everyItem(is(0))));
    }

    @Test
    void mesureASurveillerDansLeProfilSanteLimiteAModere() throws Exception {
        health(HealthClearance.TO_WATCH, "Tension arterielle a surveiller (16/10)");

        mockMvc.perform(get(URL).param("userId", "senior-tension").param("date", DAY.toString()))
                .andExpect(jsonPath("$.maxIntensity").value("MODERATE"))
                .andExpect(jsonPath("$.reasons[0]").value("Tension arterielle a surveiller (16/10)"))
                .andExpect(jsonPath("$.activities[*].intensity", everyItem(not("HIGH"))));
    }

    @Test
    void profilSanteIndisponibleModePrudent() throws Exception {
        health(HealthClearance.UNAVAILABLE, "Profil sante momentanement indisponible : mode prudent");

        mockMvc.perform(get(URL).param("userId", "senior-x").param("date", DAY.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.healthStatus").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.maxIntensity").value("MODERATE"));
    }

    @Test
    void nuitDifficileRecueParKafkaLimiteAActiviteDouce() throws Exception {
        health(HealthClearance.STABLE);
        sleepRecoveryService.record(new PoorNightDetectedEvent("evt-nuit-1", "senior-nuit", 7L,
                DAY.minusDays(1), 1, 4, 240));

        mockMvc.perform(get(URL).param("userId", "senior-nuit").param("date", DAY.toString()))
                .andExpect(jsonPath("$.maxIntensity").value("LOW"))
                .andExpect(jsonPath("$.reasons[0]", containsString("Nuit difficile")))
                .andExpect(jsonPath("$.activities[*].intensity", everyItem(is("LOW"))));

        // Le lendemain du lendemain, la nuit difficile ne compte plus
        mockMvc.perform(get(URL).param("userId", "senior-nuit").param("date", DAY.plusDays(1).toString()))
                .andExpect(jsonPath("$.maxIntensity").value("HIGH"));
    }

    @Test
    void unMemeEvenementKafkaRecuDeuxFoisNestEnregistreQuUneFois() {
        var event = new PoorNightDetectedEvent("evt-doublon", "senior-d", 8L, DAY, 2, 3, 300);
        assertThat(sleepRecoveryService.record(event)).isTrue();
        assertThat(sleepRecoveryService.record(event)).isFalse();
    }

    @Test
    void alerteDeMobiliteOuverteLimiteAModere() throws Exception {
        health(HealthClearance.STABLE);
        mockMvc.perform(post("/api/v1/activity/alerts").contentType(MediaType.APPLICATION_JSON).content("""
                        {"userId": "senior-alerte", "detectedOn": "2026-12-13", "alertType": "STEP_DROP",
                         "baselineValue": 4000, "observedValue": 2000}
                        """))
                .andExpect(status().isCreated());

        mockMvc.perform(get(URL).param("userId", "senior-alerte").param("date", DAY.toString()))
                .andExpect(jsonPath("$.maxIntensity").value("MODERATE"))
                .andExpect(jsonPath("$.reasons[0]", containsString("STEP_DROP")));
    }

    @Test
    void lesActivitesLesMieuxNoteesParLesSeniorsSontProposeesEnPremier() throws Exception {
        health(HealthClearance.STABLE);
        // Deux seances notees 5 et 4 sur "Yoga doux", une seance notee 2 sur "Marche lente"
        long yoga = typeId("Yoga doux");
        long marche = typeId("Marche lente");
        feedback(session("senior-a", yoga), 5);
        feedback(session("senior-b", yoga), 4);
        feedback(session("senior-c", marche), 2);

        mockMvc.perform(get(URL).param("userId", "senior-hub").param("date", DAY.toString()))
                .andExpect(jsonPath("$.activities[0].name").value("Yoga doux"))
                .andExpect(jsonPath("$.activities[0].averageRating").value(4.5))
                .andExpect(jsonPath("$.activities[0].reviewCount").value(2))
                .andExpect(jsonPath("$.activities[1].name").value("Marche lente"))
                .andExpect(jsonPath("$.activities[1].averageRating").value(2.0))
                .andExpect(jsonPath("$.activities[2].averageRating").doesNotExist());
    }

    private long typeId(String name) throws Exception {
        String json = mockMvc.perform(get("/api/v1/activity/activity-types")).andReturn().getResponse().getContentAsString();
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("\\{\"id\":(\\d+),\"name\":\"" + name + "\"").matcher(json);
        assertThat(m.find()).as("type " + name).isTrue();
        return Long.parseLong(m.group(1));
    }

    private String session(String userId, long typeId) throws Exception {
        return mockMvc.perform(post("/api/v1/activity/sessions").contentType(MediaType.APPLICATION_JSON).content("""
                        {"userId": "%s", "activityTypeId": %d, "startTime": "2026-12-10T09:00:00", "durationMinutes": 30}
                        """.formatted(userId, typeId)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
    }

    private void feedback(String sessionUrl, int rating) throws Exception {
        mockMvc.perform(put(sessionUrl + "/feedback").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\": " + rating + "}"))
                .andExpect(status().isOk());
    }

    @Test
    void fallbackDistinguePasDeProfilEtServiceIndisponible() {
        var factory = new HealthProfileClientFallbackFactory();

        assertThat(factory.create(mock(FeignException.NotFound.class)).getActivityClearance("u1").status())
                .isEqualTo(HealthClearance.NO_PROFILE);
        assertThat(factory.create(new RuntimeException("Connection refused")).getActivityClearance("u1").status())
                .isEqualTo(HealthClearance.UNAVAILABLE);
    }
}
