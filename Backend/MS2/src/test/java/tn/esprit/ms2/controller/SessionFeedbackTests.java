package tn.esprit.ms2.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms2.event.SessionReviewedEvent;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Avis du senior sur une seance : regles de validation et evenement publie pour le hub d'activites (MS5). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@RecordApplicationEvents
class SessionFeedbackTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationEvents events;

    private String createSession(LocalDateTime start) throws Exception {
        String types = mockMvc.perform(get("/api/v1/activity/activity-types")).andReturn().getResponse().getContentAsString();
        String typeId = types.replaceFirst("^\\[\\{\"id\":(\\d+).*", "$1");
        return mockMvc.perform(post("/api/v1/activity/sessions").contentType(MediaType.APPLICATION_JSON).content("""
                        {"userId": "senior-avis", "activityTypeId": %s, "startTime": "%s", "durationMinutes": 40}
                        """.formatted(typeId, start)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
    }

    @Test
    void leSeniorDonneSonAvisEtLEvenementEstPublie() throws Exception {
        String url = createSession(LocalDateTime.now().minusDays(1).withNano(0));

        mockMvc.perform(put(url + "/feedback").contentType(MediaType.APPLICATION_JSON).content("""
                        {"rating": 5, "comment": "  Tres agreable, pas fatigant  ", "recommended": true}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.feedbackRating").value(5))
                .andExpect(jsonPath("$.feedbackComment").value("Tres agreable, pas fatigant"))
                .andExpect(jsonPath("$.feedbackRecommended").value(true));

        assertThat(events.stream(SessionReviewedEvent.class)).singleElement().satisfies(e -> {
            assertThat(e.userId()).isEqualTo("senior-avis");
            assertThat(e.rating()).isEqualTo(5);
            assertThat(e.recommended()).isTrue();
            assertThat(e.activityType()).isNotBlank();
            assertThat(e.eventId()).isNotBlank();
        });

        // Un nouvel avis remplace le precedent
        mockMvc.perform(put(url + "/feedback").contentType(MediaType.APPLICATION_JSON).content("{\"rating\": 3}"))
                .andExpect(jsonPath("$.feedbackRating").value(3))
                .andExpect(jsonPath("$.feedbackComment").doesNotExist());
        assertThat(events.stream(SessionReviewedEvent.class)).hasSize(2);
    }

    @Test
    void noteHorsEchelleRefusee() throws Exception {
        String url = createSession(LocalDateTime.now().minusDays(1).withNano(0));
        mockMvc.perform(put(url + "/feedback").contentType(MediaType.APPLICATION_JSON).content("{\"rating\": 6}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put(url + "/feedback").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        assertThat(events.stream(SessionReviewedEvent.class)).isEmpty();
    }

    @Test
    void seanceIntrouvable() throws Exception {
        mockMvc.perform(put("/api/v1/activity/sessions/999999/feedback").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\": 4}"))
                .andExpect(status().isNotFound());
    }
}
