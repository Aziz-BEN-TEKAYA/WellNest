package tn.esprit.ms2.aspect;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tn.esprit.ms2.dto.MobilityAlertRequest;
import tn.esprit.ms2.dto.MobilityAlertResponse;
import tn.esprit.ms2.entity.enums.AlertType;
import tn.esprit.ms2.notification.CaregiverNotifier;
import tn.esprit.ms2.service.MobilityAlertCommandService;

import java.time.LocalDate;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;

/**
 * @Async : apres le commit d'une alerte, l'aidant est prevenu dans un thread "ms2-async-",
 * pas dans celui de l'appelant. (Pas de @Transactional ici : il faut un vrai commit.)
 */
@SpringBootTest
class AsyncNotificationTests {

    @Autowired
    private MobilityAlertCommandService alertCommandService;

    @MockitoBean
    private CaregiverNotifier notifier;

    @Test
    void laNotificationDeLAidantPartDansUnAutreThread() throws Exception {
        CompletableFuture<String> notifiedThread = new CompletableFuture<>();
        CompletableFuture<String> message = new CompletableFuture<>();
        doAnswer(inv -> {
            notifiedThread.complete(Thread.currentThread().getName());
            message.complete(inv.getArgument(1));
            return null;
        }).when(notifier).notify(eq("senior-async"), anyString());

        MobilityAlertResponse alert = alertCommandService.create(new MobilityAlertRequest(
                "senior-async", LocalDate.of(2025, 3, 10), AlertType.STEP_DROP, 5000.0, 2500.0, null));
        try {
            assertThat(notifiedThread.get(5, TimeUnit.SECONDS))
                    .startsWith("ms2-async-")
                    .isNotEqualTo(Thread.currentThread().getName());
            assertThat(message.get()).contains("beaucoup moins marche").contains("-50.0 %");
        } finally {
            alertCommandService.delete(alert.id());
        }
    }
}
