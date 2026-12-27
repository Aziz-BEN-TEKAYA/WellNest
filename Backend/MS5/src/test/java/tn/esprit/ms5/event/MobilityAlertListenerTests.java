package tn.esprit.ms5.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.config.security.SecurityRole;
import tn.esprit.ms5.dto.analysis.ParticipationAnalysisResponse;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.Interaction;
import tn.esprit.ms5.entity.SharingPermission;
import tn.esprit.ms5.entity.Visit;
import tn.esprit.ms5.entity.enums.ContactType;
import tn.esprit.ms5.entity.enums.DataCategory;
import tn.esprit.ms5.entity.enums.DataSource;
import tn.esprit.ms5.entity.enums.InteractionType;
import tn.esprit.ms5.repository.ContactRepository;
import tn.esprit.ms5.repository.InteractionRepository;
import tn.esprit.ms5.repository.ProcessedEventRepository;
import tn.esprit.ms5.service.ConsentRecorder;
import tn.esprit.ms5.service.ParticipationAnalysisService;

/** Chaque test utilise son propre senior : aucun nettoyage de la base n'est necessaire. */
@SpringBootTest
@ActiveProfiles("dev")
class MobilityAlertListenerTests {

    @Autowired MobilityAlertListener listener;
    @Autowired ContactRepository contacts;
    @Autowired InteractionRepository interactions;
    @Autowired ProcessedEventRepository processedEvents;
    @Autowired ConsentRecorder consentRecorder;
    @Autowired ParticipationAnalysisService analysisService;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void consentGranted_recordsOneAlertForAuthorizedCaregiverOnly() {
        String senior = newId();
        Contact allowed = caregiver(senior);
        grant(allowed, DataCategory.PHYSICAL_ACTIVITY);
        Contact other = caregiver(senior);
        String eventId = newId();

        listener.onMessage(json(eventId, senior, "STEP_DROP", -50));

        assertThat(alerts(allowed)).singleElement().satisfies(alert -> {
            assertThat(alert.getSource()).isEqualTo(DataSource.ALERT);
            assertThat(alert.getNotes()).isEqualTo("Baisse du nombre de pas de 50 % : prendre des nouvelles");
        });
        assertThat(alerts(other)).isEmpty();
        assertThat(processedEvents.existsById(eventId)).isTrue();
    }

    @Test
    void noConsent_orConsentForAnotherCategory_recordsNothing() {
        String senior = newId();
        Contact contact = caregiver(senior);
        grant(contact, DataCategory.HEALTH_PROFILE);

        listener.onMessage(json(newId(), senior, "STEP_DROP", -50));

        assertThat(alerts(contact)).isEmpty();
    }

    @Test
    void revokedConsent_recordsNothing() {
        String senior = newId();
        Contact contact = caregiver(senior);
        SharingPermission permission = grant(contact, DataCategory.PHYSICAL_ACTIVITY);
        consentRecorder.revoke(permission, senior, Instant.now());

        listener.onMessage(json(newId(), senior, "STEP_DROP", -50));

        assertThat(alerts(contact)).isEmpty();
    }

    @Test
    void sameEventTwice_recordsOneAlert() {
        String senior = newId();
        Contact contact = caregiver(senior);
        grant(contact, DataCategory.PHYSICAL_ACTIVITY);
        String message = json(newId(), senior, "STEP_DROP", -50);

        listener.onMessage(message);
        listener.onMessage(message);

        assertThat(alerts(contact)).hasSize(1);
    }

    @Test
    void sameEventSimultaneously_recordsOneAlert() throws InterruptedException {
        String senior = newId();
        Contact contact = caregiver(senior);
        grant(contact, DataCategory.PHYSICAL_ACTIVITY);
        String message = json(newId(), senior, "STEP_DROP", -50);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        for (int i = 0; i < 2; i++) {
            pool.submit(() -> {
                start.await();
                listener.onMessage(message); // le perdant peut echouer : Kafka le rejouerait
                return null;
            });
        }
        start.countDown();
        pool.shutdown();

        assertThat(pool.awaitTermination(20, TimeUnit.SECONDS)).isTrue();
        assertThat(alerts(contact)).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "SEDENTARY_INCREASE | 40  | Temps sédentaire en hausse de 40 % : prendre des nouvelles",
            "ACTIVITY_DROP      | -30 | Baisse de l'activité physique de 30 % : prendre des nouvelles"
    })
    void messageDependsOnAlertType(String type, int deviation, String expected) {
        String senior = newId();
        Contact contact = caregiver(senior);
        grant(contact, DataCategory.PHYSICAL_ACTIVITY);

        listener.onMessage(json(newId(), senior, type, deviation));

        assertThat(alerts(contact)).extracting(Interaction::getNotes).containsExactly(expected);
    }

    @Test
    void unreadableMessage_isIgnored() {
        listener.onMessage("ceci n'est pas du JSON");
    }

    @Test
    void analysis_countsManualAndSyntheticButNotAlerts() {
        String senior = newId();
        Contact contact = caregiver(senior);
        LocalDateTime yesterday = LocalDateTime.now().minusDays(1);
        LocalDateTime previousPeriod = LocalDateTime.now().minusDays(40);
        interaction(senior, contact, DataSource.MANUAL, yesterday);
        interaction(senior, contact, DataSource.SYNTHETIC, yesterday);
        interaction(senior, contact, DataSource.ALERT, yesterday);
        interaction(senior, contact, DataSource.MANUAL, previousPeriod);
        interaction(senior, contact, DataSource.ALERT, previousPeriod);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new CurrentUser(senior, "Test", SecurityRole.RETIREE), null, List.of()));

        ParticipationAnalysisResponse result = analysisService.recompute(null);

        assertThat(result.interactionCount()).isEqualTo(2);
        assertThat(result.baselineAverage()).isEqualTo(0.33); // 1 echange reel sur 3 periodes
    }

    // ---------------------------------------------------------------- utilitaires

    private static String newId() {
        return UUID.randomUUID().toString();
    }

    private Contact caregiver(String senior) {
        Contact contact = new Contact(senior, "Senior Test", "Aidant", "Test", ContactType.FAMILY);
        contact.setCaregiver(true);
        contact.setPhone("+21620000000");
        contact.setLinkedUserId(newId());
        contact.setCreatedAt(Instant.now());
        contact.setUpdatedAt(Instant.now());
        return contacts.saveAndFlush(contact);
    }

    private SharingPermission grant(Contact contact, DataCategory category) {
        Instant now = Instant.now();
        SharingPermission permission = new SharingPermission(contact, category, true, now, null, now);
        consentRecorder.grant(permission, contact.getOwnerId(), now);
        return permission;
    }

    private void interaction(String senior, Contact contact, DataSource source, LocalDateTime when) {
        interactions.saveAndFlush(new Interaction(senior, contact, (Visit) null, InteractionType.PHONE_CALL,
                when, null, null, source, Instant.now()));
    }

    private List<Interaction> alerts(Contact contact) {
        return interactions.search(contact.getId(), contact.getOwnerId(),
                LocalDateTime.now().minusDays(2), LocalDateTime.now().plusDays(2));
    }

    private static String json(String eventId, String senior, String type, int deviation) {
        return """
                {"eventId":"%s","occurredAt":"2026-12-27T08:00:00Z","userId":"%s","alertId":3,
                 "alertType":"%s","detectedOn":"2026-12-27","baselineValue":4000.0,
                 "observedValue":2000.0,"deviationPercent":%d}
                """.formatted(eventId, senior, type, deviation);
    }
}
