package tn.esprit.ms5.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.Interaction;
import tn.esprit.ms5.entity.SharingPermission;
import tn.esprit.ms5.entity.Visit;
import tn.esprit.ms5.entity.enums.ContactType;
import tn.esprit.ms5.entity.enums.DataCategory;
import tn.esprit.ms5.entity.enums.VisitStatus;
import tn.esprit.ms5.repository.ContactRepository;
import tn.esprit.ms5.repository.InteractionRepository;
import tn.esprit.ms5.repository.VisitRepository;
import tn.esprit.ms5.service.ConsentRecorder;

@SpringBootTest
@ActiveProfiles("dev")
class CaregiverEventListenersTests {

    @Autowired CaregiverEventListeners listeners;
    @Autowired ContactRepository contacts;
    @Autowired InteractionRepository interactions;
    @Autowired VisitRepository visits;
    @Autowired ConsentRecorder consentRecorder;

    @Test
    void measurement_needsHealthConsent() {
        String senior = newId();
        Contact allowed = caregiver(senior, DataCategory.HEALTH_PROFILE);
        Contact other = caregiver(senior, DataCategory.PHYSICAL_ACTIVITY);

        listeners.onMeasurementToWatch("""
                {"eventId":"%s","userId":"%s","name":"Tension arterielle","value":16.0,"unit":"mmHg"}
                """.formatted(newId(), senior));

        assertThat(alerts(allowed)).extracting(Interaction::getNotes)
                .containsExactly("Tension arterielle à surveiller (16 mmHg) : prendre des nouvelles");
        assertThat(alerts(other)).isEmpty();
    }

    @Test
    void order_createsOneVisitPerItemToInstall_onlyOnce() {
        String senior = newId();
        Contact contact = caregiver(senior, DataCategory.HOME_SAFETY);
        String message = order(senior, true);

        listeners.onOrderPlaced(message);
        listeners.onOrderPlaced(message);

        assertThat(visitsOf(contact)).singleElement().satisfies(visit -> {
            assertThat(visit.getStatus()).isEqualTo(VisitStatus.PLANNED);
            assertThat(visit.getTitle()).isEqualTo("Installation : Barre d'appui");
        });
    }

    @Test
    void order_withoutInstallationOrConsent_createsNothing() {
        String senior = newId();
        Contact allowed = caregiver(senior, DataCategory.HOME_SAFETY);
        String otherSenior = newId();
        Contact refused = caregiver(otherSenior, DataCategory.HEALTH_PROFILE);

        listeners.onOrderPlaced(order(senior, false));
        listeners.onOrderPlaced(order(otherSenior, true));

        assertThat(visitsOf(allowed)).isEmpty();
        assertThat(visitsOf(refused)).isEmpty();
    }

    @Test
    void dailyReport_alertsOnlyWhenSomethingToWatch() {
        String senior = newId();
        Contact contact = caregiver(senior, DataCategory.HEALTH_PROFILE);

        listeners.onDailyReport(report(senior, 0));
        assertThat(alerts(contact)).isEmpty();

        listeners.onDailyReport(report(senior, 2));
        assertThat(alerts(contact)).extracting(Interaction::getNotes)
                .containsExactly("Rapport du jour : 2 points à surveiller");
    }

    @Test
    void poorNights_alertAtThirdNight_onlyOncePerPeriod() {
        String senior = newId();
        Contact contact = caregiver(senior, DataCategory.SLEEP_WELLNESS);
        LocalDate day = LocalDate.of(2026, 12, 10);

        night(senior, day);
        night(senior, day.plusDays(1));
        assertThat(alerts(contact)).isEmpty();

        night(senior, day.plusDays(2));
        night(senior, day.plusDays(3));
        assertThat(alerts(contact)).hasSize(1);
    }

    @Test
    void poorNights_spreadOverMoreThanSevenDays_doNotAlert() {
        String senior = newId();
        Contact contact = caregiver(senior, DataCategory.SLEEP_WELLNESS);
        LocalDate day = LocalDate.of(2026, 12, 1);

        night(senior, day);
        night(senior, day.plusDays(5));
        night(senior, day.plusDays(10));

        assertThat(alerts(contact)).isEmpty();
    }

    @Test
    void unreadableMessages_areIgnored() {
        listeners.onMeasurementToWatch("x");
        listeners.onOrderPlaced("x");
        listeners.onDailyReport("x");
        listeners.onPoorNight("x");
    }

    private static String newId() {
        return UUID.randomUUID().toString();
    }

    private Contact caregiver(String senior, DataCategory granted) {
        Contact contact = new Contact(senior, "Senior Test", "Aidant", "Test", ContactType.FAMILY);
        contact.setCaregiver(true);
        contact.setPhone("+21620000000");
        contact.setLinkedUserId(newId());
        contact.setCreatedAt(Instant.now());
        contact.setUpdatedAt(Instant.now());
        Contact saved = contacts.saveAndFlush(contact);
        Instant now = Instant.now();
        consentRecorder.grant(new SharingPermission(saved, granted, true, now, null, now), senior, now);
        return saved;
    }

    private void night(String senior, LocalDate date) {
        listeners.onPoorNight("""
                {"eventId":"%s","userId":"%s","sleepRecordId":%d,"sleepDate":"%s"}
                """.formatted(newId(), senior, ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE), date));
    }

    private static String order(String senior, boolean installation) {
        return """
                {"eventId":"%s","userId":"%s","orderId":33,
                 "items":[{"productId":4,"name":"Barre d'appui","quantity":1,"installationRequired":%s}]}
                """.formatted(newId(), senior, installation);
    }

    private static String report(String senior, int points) {
        return """
                {"eventId":"%s","occurredAt":"2026-12-27T08:00:00+00:00","userId":"%s",
                 "reportId":1,"date":"2026-12-27","pointsToWatch":%d}
                """.formatted(newId(), senior, points);
    }

    private List<Interaction> alerts(Contact contact) {
        return interactions.search(contact.getId(), contact.getOwnerId(),
                LocalDateTime.now().minusDays(2), LocalDateTime.now().plusDays(2));
    }

    private List<Visit> visitsOf(Contact contact) {
        return visits.search(contact.getId(), contact.getOwnerId(),
                LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(10));
    }
}
