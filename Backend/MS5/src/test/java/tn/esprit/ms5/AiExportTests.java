package tn.esprit.ms5;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import tn.esprit.ms5.dto.export.AiExportRow;
import tn.esprit.ms5.entity.Interaction;
import tn.esprit.ms5.entity.Visit;
import tn.esprit.ms5.entity.enums.DataSource;
import tn.esprit.ms5.entity.enums.InteractionType;
import tn.esprit.ms5.repository.InteractionRepository;
import tn.esprit.ms5.service.AiExportService;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:export;DB_CLOSE_DELAY=-1")
@ActiveProfiles("dev")
class AiExportTests {

    @Value("${local.server.port}") int port;
    @Autowired AiExportService exportService;
    @Autowired InteractionRepository interactions;

    @Test
    void oneRowPerDayWithZeros_withoutAlertsNorToday() {
        String senior = UUID.randomUUID().toString();
        LocalDate today = LocalDate.now(ZoneId.of("Africa/Tunis"));
        save(senior, DataSource.MANUAL, today.minusDays(3).atTime(10, 0));
        save(senior, DataSource.MANUAL, today.minusDays(3).atTime(18, 0));
        save(senior, DataSource.ALERT, today.minusDays(2).atTime(10, 0));
        save(senior, DataSource.MANUAL, today.atTime(0, 30));

        List<AiExportRow> rows = exportService.socialInteractions().stream()
                .filter(r -> r.userId().equals(senior))
                .toList();

        assertThat(rows).extracting(AiExportRow::value).containsExactly(2.0, 0.0, 0.0);
        assertThat(rows.get(0).timestamp()).isEqualTo(today.minusDays(3).atStartOfDay());
    }

    @Test
    void exportIsReservedToAiEngineAndAdmin() throws Exception {
        assertThat(status("/api/ms5/export/ai", "AI_ENGINE")).isEqualTo(200);
        assertThat(status("/api/ms5/export/ai", "ADMIN")).isEqualTo(200);
        assertThat(status("/api/ms5/export/ai", "RETIREE")).isEqualTo(403);
        assertThat(status("/api/contacts", "AI_ENGINE")).isEqualTo(403);
    }

    private void save(String senior, DataSource source, LocalDateTime when) {
        interactions.saveAndFlush(new Interaction(senior, null, (Visit) null, InteractionType.PHONE_CALL,
                when, null, null, source, Instant.now()));
    }

    private int status(String path, String role) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("X-Dev-User-Id", "test")
                .header("X-Dev-Role", role)
                .build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
