package tn.esprit.ms5;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.config.security.SecurityRole;
import tn.esprit.ms5.entity.Activity;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.Participation;
import tn.esprit.ms5.entity.enums.ActivityCategory;
import tn.esprit.ms5.entity.enums.ActivityType;
import tn.esprit.ms5.entity.enums.ActivityVisibility;
import tn.esprit.ms5.entity.enums.ContactType;
import tn.esprit.ms5.entity.enums.ParticipationOrigin;
import tn.esprit.ms5.entity.enums.ParticipationStatus;
import tn.esprit.ms5.entity.enums.UserRole;
import tn.esprit.ms5.repository.ActivityRepository;
import tn.esprit.ms5.repository.ContactRepository;
import tn.esprit.ms5.repository.ParticipationRepository;
import tn.esprit.ms5.service.ContactService;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:deactivation;DB_CLOSE_DELAY=-1")
@ActiveProfiles("dev")
class ContactDeactivationTests {

    @Autowired ContactService contactService;
    @Autowired ContactRepository contacts;
    @Autowired ActivityRepository activities;
    @Autowired ParticipationRepository participations;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deactivatingCaregiver_cancelsOnlyInvitationsLinkedToHim() {
        String senior = newId();
        Contact karim = contact(senior);
        Contact other = contact(senior);
        Activity bySenior = activity(senior, UserRole.RETIREE);
        Activity byKarim = activity(karim.getLinkedUserId(), UserRole.CAREGIVER);

        Participation toKarim = invite(bySenior, karim, karim.getLinkedUserId(), UserRole.CAREGIVER);
        Participation toOther = invite(bySenior, other, other.getLinkedUserId(), UserRole.CAREGIVER);
        Participation fromKarim = invite(byKarim, null, senior, UserRole.RETIREE);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new CurrentUser(senior, "Test", SecurityRole.RETIREE), null, List.of()));

        contactService.deactivate(karim.getId());

        assertThat(status(toKarim)).isEqualTo(ParticipationStatus.CANCELLED);
        assertThat(status(fromKarim)).isEqualTo(ParticipationStatus.CANCELLED);
        assertThat(status(toOther)).isEqualTo(ParticipationStatus.PENDING);
    }

    private static String newId() {
        return UUID.randomUUID().toString();
    }

    private Contact contact(String senior) {
        Contact contact = new Contact(senior, "Senior Test", "Aidant", "Test", ContactType.FAMILY);
        contact.setCaregiver(true);
        contact.setPhone("+21620000000");
        contact.setLinkedUserId(newId());
        contact.setCreatedAt(Instant.now());
        contact.setUpdatedAt(Instant.now());
        return contacts.saveAndFlush(contact);
    }

    private Activity activity(String organizerId, UserRole role) {
        Activity activity = new Activity(organizerId, "Organisateur", role, "Club de lecture",
                ActivityCategory.CULTURE_ARTS, ActivityType.WORKSHOP, ActivityVisibility.INVITATION_ONLY,
                LocalDateTime.now().plusDays(4), LocalDateTime.now().plusDays(4).plusHours(1), 10);
        activity.setCreatedAt(Instant.now());
        activity.setUpdatedAt(Instant.now());
        return activities.saveAndFlush(activity);
    }

    private Participation invite(Activity activity, Contact contact, String userId, UserRole role) {
        return participations.saveAndFlush(new Participation(activity, contact, userId, "Invite", role,
                ParticipationOrigin.INVITATION, null, Instant.now()));
    }

    private ParticipationStatus status(Participation participation) {
        return participations.findById(participation.getId()).orElseThrow().getStatus();
    }
}
