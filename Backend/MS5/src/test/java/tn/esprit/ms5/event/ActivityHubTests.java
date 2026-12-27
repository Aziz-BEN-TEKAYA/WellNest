package tn.esprit.ms5.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.config.security.SecurityRole;
import tn.esprit.ms5.dto.hub.ActivityHubResponse;
import tn.esprit.ms5.entity.Activity;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.enums.ActivityCategory;
import tn.esprit.ms5.entity.enums.ActivityType;
import tn.esprit.ms5.entity.enums.ActivityVisibility;
import tn.esprit.ms5.entity.enums.ContactType;
import tn.esprit.ms5.entity.enums.UserRole;
import tn.esprit.ms5.repository.ActivityRepository;
import tn.esprit.ms5.repository.ContactRepository;
import tn.esprit.ms5.repository.PhysicalActivityReviewRepository;
import tn.esprit.ms5.service.ActivityHubService;

/** Base videe des avis avant chaque test ; chaque test a son propre senior. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:hub;DB_CLOSE_DELAY=-1")
@ActiveProfiles("dev")
class ActivityHubTests {

    @Autowired ActivityReviewListener listener;
    @Autowired ActivityHubService hubService;
    @Autowired ContactRepository contacts;
    @Autowired ActivityRepository activities;
    @Autowired PhysicalActivityReviewRepository reviews;

    private String senior;
    private String karim;
    private String leila;

    @BeforeEach
    void setUp() {
        reviews.deleteAll();
        activities.deleteAll();
        senior = newId();
        karim = relative();
        leila = relative();
        login(SecurityRole.RETIREE);
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void twoRelativesLoveAquagym_suggestsGroupOuting() {
        send(newId(), karim, 1L, 5);
        send(newId(), leila, 2L, 5);

        ActivityHubResponse hub = hubService.hub();

        assertThat(hub.physicalActivities()).singleElement().satisfies(a -> {
            assertThat(a.averageRating()).isEqualTo(5.0);
            assertThat(a.reviewCount()).isEqualTo(2);
            assertThat(a.recommendedCount()).isEqualTo(2);
            assertThat(a.lastComments()).hasSize(2);
        });
        assertThat(hub.lovedByMyCircle()).singleElement()
                .satisfies(a -> assertThat(a.relativesCount()).isEqualTo(2));
        assertThat(hub.suggestions()).containsExactly("Organiser une sortie de groupe : Aquagym");
    }

    @Test
    void oneRelativeOnly_noSuggestion() {
        send(newId(), karim, 1L, 5);
        send(newId(), newId(), 2L, 5);

        assertThat(hubService.hub().suggestions()).isEmpty();
    }

    @Test
    void modifiedReview_replacesPreviousOne() {
        send(newId(), karim, 1L, 5);
        send(newId(), karim, 1L, 2);

        ActivityHubResponse hub = hubService.hub();

        assertThat(hub.physicalActivities()).singleElement().satisfies(a -> {
            assertThat(a.reviewCount()).isEqualTo(1);
            assertThat(a.averageRating()).isEqualTo(2.0);
        });
        assertThat(hub.lovedByMyCircle()).isEmpty();
    }

    @Test
    void sameEventTwice_isCountedOnce() {
        String eventId = newId();
        send(eventId, karim, 1L, 5);
        send(eventId, karim, 2L, 5);

        assertThat(reviews.count()).isEqualTo(1);
    }

    @Test
    void upcomingActivityWithSameTitle_hidesSuggestion() {
        Activity activity = new Activity(senior, "Senior Test", UserRole.RETIREE, "Aquagym",
                ActivityCategory.SPORT_MOVEMENT, ActivityType.WORKSHOP, ActivityVisibility.CATALOG,
                LocalDateTime.now().plusDays(3), LocalDateTime.now().plusDays(3).plusHours(1), 10);
        activity.setCreatedAt(Instant.now());
        activity.setUpdatedAt(Instant.now());
        activities.saveAndFlush(activity);
        send(newId(), karim, 1L, 5);
        send(newId(), leila, 2L, 5);

        ActivityHubResponse hub = hubService.hub();

        assertThat(hub.socialActivities()).extracting(ActivityHubResponse.SocialActivity::title)
                .containsExactly("Aquagym");
        assertThat(hub.suggestions()).isEmpty();
    }

    @Test
    void hubIsReservedToTheSenior() {
        login(SecurityRole.CAREGIVER);

        assertThatThrownBy(() -> hubService.hub()).isInstanceOf(AccessDeniedException.class);
    }

    private static String newId() {
        return UUID.randomUUID().toString();
    }

    private String relative() {
        Contact contact = new Contact(senior, "Senior Test", "Proche", "Test", ContactType.FAMILY);
        contact.setPhone("+216" + ThreadLocalRandom.current().nextInt(10_000_000, 99_999_999));
        contact.setLinkedUserId(newId());
        contact.setCreatedAt(Instant.now());
        contact.setUpdatedAt(Instant.now());
        return contacts.saveAndFlush(contact).getLinkedUserId();
    }

    private void login(SecurityRole role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new CurrentUser(senior, "Test", role), null, List.of()));
    }

    private void send(String eventId, String userId, long sessionId, int rating) {
        listener.onMessage("""
                {"eventId":"%s","occurredAt":"%s","userId":"%s","sessionId":%d,"activityTypeId":11,
                 "activityType":"Aquagym","category":"Activites aquatiques","intensity":"MODERATE",
                 "rating":%d,"comment":"Tres agreable","recommended":true}
                """.formatted(eventId, Instant.now(), userId, sessionId, rating));
    }
}
