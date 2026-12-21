package tn.esprit.ms2.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms2.entity.DailyActivitySummary;
import tn.esprit.ms2.entity.enums.DataSource;
import tn.esprit.ms2.repository.DailyActivitySummaryRepository;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AiExportTests {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private DailyActivitySummaryRepository summaryRepository;

    @Test
    void lesResumesSontExportesAuFormatCommunSansLesChampsNonSaisis() throws Exception {
        summaryRepository.save(DailyActivitySummary.builder().userId("senior-export").date(LocalDate.of(2026, 11, 10))
                .steps(4210).activeMinutes(35).sedentaryMinutes(0).source(DataSource.MANUAL).build());

        mockMvc.perform(get("/api/v1/activity/export/ai"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.userId == 'senior-export')].metric",
                        containsInAnyOrder("daily_steps", "daily_active_minutes")))
                .andExpect(jsonPath("$[?(@.metric == 'daily_steps' && @.userId == 'senior-export')].value").value(4210.0))
                .andExpect(jsonPath("$[?(@.metric == 'daily_steps' && @.userId == 'senior-export')].timestamp")
                        .value("2026-11-10T00:00:00"))
                .andExpect(jsonPath("$[?(@.metric == 'daily_steps' && @.userId == 'senior-export')].quality")
                        .value("COMPLETE"));
    }
}
