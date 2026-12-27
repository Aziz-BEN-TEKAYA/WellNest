package tn.esprit.ms4.event;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tn.esprit.ms4.repository.SleepRecordRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Evenement A3 (nuit difficile). KafkaTemplate est simule : aucun broker necessaire.
 * Pas de @Transactional ici : l'evenement part apres le commit, un rollback de test l'empecherait.
 */
@SpringBootTest(properties = "wellnest.kafka.enabled=true")
@AutoConfigureMockMvc
class PoorNightEventTest {

    private static final String TOPIC = "wellnest.sleep.poor-night-detected";
    private static final String USER = "6f1c2a3e-0001-4a1b-9c1d-000000000001";

    @Autowired MockMvc mvc;
    @Autowired SleepRecordRepository repository;
    @Autowired JsonMapper jsonMapper;
    @MockitoBean KafkaTemplate<String, String> kafka;

    @AfterEach
    void clean() {
        repository.deleteAll();
    }

    /** Nuit du 12 au 13 janvier 2026, coucher a minuit : l'heure du reveil donne directement la duree. */
    private ResultActions createNight(int quality, int wakings, String wakeupTime) throws Exception {
        return mvc.perform(post("/api/v1/sleep-wellness/sleep-records").header("X-User-Id", USER)
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"bedtime":"2026-01-13T00:00:00","wakeupTime":"2026-01-13T%s:00",
                         "sleepQuality":%d,"nightWakings":%d,"notes":"note privee"}
                        """.formatted(wakeupTime, quality, wakings)));
    }

    @Test
    void nuitDifficilePublieLeContratA3() throws Exception {
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(new CompletableFuture<>());

        createNight(1, 4, "04:10").andExpect(status().isCreated());

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(kafka).send(eq(TOPIC), eq(USER), json.capture());
        JsonNode event = jsonMapper.readTree(json.getValue());
        assertThat(event.propertyNames()).containsExactlyInAnyOrder("eventId", "occurredAt", "userId",
                "sleepRecordId", "sleepDate", "sleepQuality", "nightWakings", "durationMinutes");
        assertThat(UUID.fromString(event.get("eventId").asString())).isNotNull();
        assertThat(Instant.parse(event.get("occurredAt").asString())).isBeforeOrEqualTo(Instant.now());
        assertThat(event.get("userId").asString()).isEqualTo(USER);
        assertThat(event.get("sleepRecordId").asLong()).isEqualTo(repository.findAll().get(0).getId());
        assertThat(event.get("sleepDate").asString()).isEqualTo("2026-01-13");
        assertThat(event.get("sleepQuality").asInt()).isEqualTo(1);
        assertThat(event.get("nightWakings").asInt()).isEqualTo(4);
        assertThat(event.get("durationMinutes").asInt()).isEqualTo(250);
    }

    @ParameterizedTest(name = "qualite {0}, {1} reveils, reveil a {2} -> publie = {3}")
    @CsvSource({
            "2, 0, 08:00, true",    // qualite <= 2
            "3, 3, 08:00, true",    // 3 reveils
            "3, 2, 04:59, true",    // 299 min
            "3, 2, 05:00, false"    // juste au-dessus des trois seuils
    })
    void seuilsDeLaNuitDifficile(int quality, int wakings, String wakeupTime, boolean published) throws Exception {
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(new CompletableFuture<>());

        createNight(quality, wakings, wakeupTime).andExpect(status().isCreated());

        verify(kafka, times(published ? 1 : 0)).send(anyString(), anyString(), anyString());
    }

    @Test
    void uneNuitRefuseeNePublieRien() throws Exception {
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(new CompletableFuture<>());

        createNight(1, 0, "08:00").andExpect(status().isCreated());
        createNight(1, 0, "08:00").andExpect(status().isConflict());

        verify(kafka, times(1)).send(anyString(), anyString(), anyString());
    }

    @Test
    void kafkaArreteNeBloquePasLaSaisie() throws Exception {
        when(kafka.send(anyString(), anyString(), anyString())).thenThrow(new KafkaException("broker arrete"));

        createNight(1, 0, "08:00").andExpect(status().isCreated());

        assertThat(repository.count()).isEqualTo(1);
    }
}
