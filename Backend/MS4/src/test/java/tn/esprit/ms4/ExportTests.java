package tn.esprit.ms4;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Export lu par l'AI Engine (MS7) : GET /export/ai, sans X-User-Id. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ExportTests {

    private static final String BASE = "/api/v1/sleep-wellness";

    @Autowired
    private MockMvc mvc;

    private void create(String path, String json) throws Exception {
        mvc.perform(post(BASE + path).header("X-User-Id", "fatima")
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
    }

    @Test
    void uneValeurParJourEtParMetrique() throws Exception {
        create("/sleep-records", """
                {"bedtime":"2026-01-12T23:00:00","wakeupTime":"2026-01-13T06:00:00","sleepQuality":4,"notes":"note privee"}""");
        create("/mood-entries", """
                {"moodLevel":"GOOD","recordedAt":"2026-01-13T09:00:00","description":"note privee"}""");
        create("/mood-entries", """
                {"moodLevel":"VERY_GOOD","recordedAt":"2026-01-13T20:00:00"}""");
        create("/stress-entries", """
                {"stressLevel":2,"recordedAt":"2026-01-13T09:00:00","notes":"note privee"}""");

        mvc.perform(get(BASE + "/export/ai"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[?(@.metric == 'sleep_minutes')].value", contains(420.0)))
                .andExpect(jsonPath("$[?(@.metric == 'sleep_minutes')].unit", contains("min")))
                .andExpect(jsonPath("$[?(@.metric == 'mood_score')].value", contains(4.5)))
                .andExpect(jsonPath("$[?(@.metric == 'stress_level')].value", contains(2.0)))
                .andExpect(jsonPath("$[0].userId").value("fatima"))
                .andExpect(jsonPath("$[0].timestamp").value("2026-01-13T00:00:00"))
                .andExpect(jsonPath("$[0].source").value("MANUAL"))
                .andExpect(jsonPath("$[0].quality").value("COMPLETE"))
                .andExpect(content().string(not(containsString("note privee"))));
    }
}
