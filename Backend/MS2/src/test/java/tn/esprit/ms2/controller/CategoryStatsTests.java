package tn.esprit.ms2.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms2.entity.ActivityType;
import tn.esprit.ms2.repository.ActivityTypeRepository;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Requetes qui traversent seance -> type -> categorie : bilan JPQL (JOIN) et filtre par mots-cles. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CategoryStatsTests {

    private static final String SESSIONS = "/api/v1/activity/sessions";
    private static final String STATS = SESSIONS + "/stats/by-category";
    private static final String USER = "stats-user";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ActivityTypeRepository types;

    private ActivityType first;
    private ActivityType second;

    @BeforeEach
    void troisSeancesDansDeuxCategories() throws Exception {
        List<ActivityType> all = types.findAll();
        first = all.get(0);
        second = all.stream().filter(t -> !t.getCategory().getId().equals(first.getCategory().getId()))
                .findFirst().orElseThrow();
        addSession(USER, first, "2025-06-10", 20, 1000, 4);
        addSession(USER, first, "2025-06-11", 15, 500, 0); // effort non note
        addSession(USER, second, "2025-06-12", 60, 0, 6);
        addSession("autre-senior", first, "2025-06-10", 500, 0, 9);
    }

    @Test
    void regroupeLesSeancesParCategorieLaPlusPratiqueeEnPremier() throws Exception {
        mockMvc.perform(get(STATS).param("userId", USER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].categoryName").value(second.getCategory().getName()))
                .andExpect(jsonPath("$[0].totalMinutes").value(60))
                .andExpect(jsonPath("$[1].categoryId").value(first.getCategory().getId()))
                .andExpect(jsonPath("$[1].sessionCount").value(2))
                .andExpect(jsonPath("$[1].totalMinutes").value(35))
                .andExpect(jsonPath("$[1].totalDistanceMeters").value(1500.0))
                // La seance sans effort note ne fait pas baisser la moyenne
                .andExpect(jsonPath("$[1].averageEffort").value(4.0));
    }

    @Test
    void respecteLaPeriode() throws Exception {
        mockMvc.perform(get(STATS).param("userId", USER).param("from", "2025-06-11").param("to", "2025-06-11"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].totalMinutes").value(15))
                .andExpect(jsonPath("$[0].averageEffort").isEmpty());
        mockMvc.perform(get(STATS).param("userId", USER).param("from", "2025-06-12").param("to", "2025-06-10"))
                .andExpect(status().isUnprocessableContent());
        mockMvc.perform(get(STATS).param("userId", "inconnu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void filtreLesSeancesDUneCategorie() throws Exception {
        mockMvc.perform(get(SESSIONS).param("userId", USER)
                        .param("categoryId", first.getCategory().getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].activityTypeName").value(first.getName()));
    }

    private void addSession(String userId, ActivityType type, String day, int minutes, int meters, int effort)
            throws Exception {
        String optionalEffort = effort == 0 ? "" : ", \"perceivedEffort\": " + effort;
        mockMvc.perform(post(SESSIONS).contentType(MediaType.APPLICATION_JSON).content("""
                        {"userId": "%s", "activityTypeId": %d, "startTime": "%sT09:00:00",
                         "durationMinutes": %d, "distanceMeters": %d%s}
                        """.formatted(userId, type.getId(), day, minutes, meters, optionalEffort)))
                .andExpect(status().isCreated());
    }
}
