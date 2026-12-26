package tn.esprit.ms5.config;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.ms5.entity.Activity;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.Interaction;
import tn.esprit.ms5.entity.Participation;
import tn.esprit.ms5.entity.SharingPermission;
import tn.esprit.ms5.entity.Visit;
import tn.esprit.ms5.entity.enums.ActivityCategory;
import tn.esprit.ms5.entity.enums.ActivityType;
import tn.esprit.ms5.entity.enums.ActivityVisibility;
import tn.esprit.ms5.entity.enums.ContactType;
import tn.esprit.ms5.entity.enums.DataCategory;
import tn.esprit.ms5.entity.enums.DataSource;
import tn.esprit.ms5.entity.enums.InteractionType;
import tn.esprit.ms5.entity.enums.ParticipationOrigin;
import tn.esprit.ms5.entity.enums.UserRole;
import tn.esprit.ms5.repository.ActivityRepository;
import tn.esprit.ms5.repository.ContactRepository;
import tn.esprit.ms5.repository.InteractionRepository;
import tn.esprit.ms5.repository.ParticipationRepository;
import tn.esprit.ms5.repository.VisitRepository;
import tn.esprit.ms5.service.ConsentRecorder;

/**
 * Donnees de demonstration pour les comptes de test du realm Keycloak « wellnest ».
 * Le senior Fatima a trois proches : Karim (son fils, aidant, compte lie), Leila (sa specialiste,
 * compte lie) et Amel (une amie, sans compte). Sans compte lie, aucune autorisation n'est possible :
 * c'est pour cela que Karim et Leila ont un linkedUserId, qu'aucun ecran ne saisit.
 * Rien n'est cree si le senior a deja des contacts. Desactiver avec WELLNEST_DEMO_DATA=false.
 */
@Component
@ConditionalOnProperty(name = "wellnest.demo-data.enabled", havingValue = "true")
public class DemoDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

    static final String SENIOR_ID = "6f1c2a3e-0001-4a1b-9c1d-000000000001";
    static final String CAREGIVER_ID = "6f1c2a3e-0002-4a1b-9c1d-000000000002";
    static final String SPECIALIST_ID = "6f1c2a3e-0004-4a1b-9c1d-000000000004";
    private static final String SENIOR_NAME = "Fatima Senior";

    private final ContactRepository contacts;
    private final VisitRepository visits;
    private final InteractionRepository interactions;
    private final ActivityRepository activities;
    private final ParticipationRepository participations;
    private final ConsentRecorder consentRecorder;
    private final Clock clock;

    public DemoDataInitializer(ContactRepository contacts, VisitRepository visits,
                               InteractionRepository interactions, ActivityRepository activities,
                               ParticipationRepository participations, ConsentRecorder consentRecorder,
                               Clock clock) {
        this.contacts = contacts;
        this.visits = visits;
        this.interactions = interactions;
        this.activities = activities;
        this.participations = participations;
        this.consentRecorder = consentRecorder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!contacts.findByOwnerId(SENIOR_ID).isEmpty()) {
            return;
        }
        Instant now = Instant.now(clock);
        LocalDate today = LocalDate.now(clock);

        Contact karim = contact("Karim", "Aidant", "Votre fils", ContactType.FAMILY, true,
                "+21620000001", "karim@wellnest.test", CAREGIVER_ID, now);
        Contact leila = contact("Leila", "Specialiste", "Votre kinésithérapeute", ContactType.PROFESSIONAL, false,
                "+21620000002", "leila@wellnest.test", SPECIALIST_ID, now);
        contact("Amel", "Ben Salah", "Amie, club de lecture", ContactType.FRIEND, false,
                "+21620000003", null, null, now);

        // Karim peut voir l'activite physique et la securite a domicile ; Leila la sante.
        grant(karim, DataCategory.PHYSICAL_ACTIVITY, now);
        grant(karim, DataCategory.HOME_SAFETY, now);
        grant(leila, DataCategory.HEALTH_PROFILE, now);

        visit(karim, "Visite de Karim", today.plusDays(2).atTime(15, 0), "À la maison", now);
        visit(leila, "Séance de kinésithérapie", today.plusDays(5).atTime(10, 30), "Cabinet du quartier", now);

        interactions.save(new Interaction(SENIOR_ID, karim, (Visit) null, InteractionType.PHONE_CALL,
                today.minusDays(1).atTime(18, 15), 20, "Appel du soir", DataSource.MANUAL, now));
        interactions.save(new Interaction(SENIOR_ID, leila, (Visit) null, InteractionType.IN_PERSON,
                today.minusDays(3).atTime(10, 0), 45, "Séance au cabinet", DataSource.MANUAL, now));

        // Une invitation de Karim (aidant) a une sortie : le senior repond depuis la page.
        Activity club = new Activity(CAREGIVER_ID, "Karim Aidant", UserRole.CAREGIVER, "Club de lecture",
                ActivityCategory.CULTURE_ARTS, ActivityType.GATHERING, ActivityVisibility.INVITATION_ONLY,
                today.plusDays(4).atTime(LocalTime.of(16, 0)), today.plusDays(4).atTime(LocalTime.of(17, 30)), 8);
        club.setLocation("Bibliothèque du quartier");
        club.setCity("Tunis");
        club.setCreatedAt(now);
        club.setUpdatedAt(now);
        activities.save(club);
        participations.save(new Participation(club, null, SENIOR_ID, SENIOR_NAME, UserRole.RETIREE,
                ParticipationOrigin.INVITATION, "Viens avec moi, maman !", now));

        log.info("Donnees de demonstration MS5 creees pour le senior {}", SENIOR_ID);
    }

    private Contact contact(String firstName, String lastName, String relation, ContactType type,
                            boolean caregiver, String phone, String email, String linkedUserId, Instant now) {
        Contact c = new Contact(SENIOR_ID, SENIOR_NAME, firstName, lastName, type);
        c.setRelationLabel(relation);
        c.setCaregiver(caregiver);
        c.setPhone(phone);
        c.setEmail(email);
        c.setLinkedUserId(linkedUserId);
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        return contacts.save(c);
    }

    private void grant(Contact contact, DataCategory category, Instant now) {
        consentRecorder.grant(new SharingPermission(contact, category, true, now, null, now), SENIOR_ID, now);
    }

    private void visit(Contact contact, String title, LocalDateTime start, String location, Instant now) {
        Visit v = new Visit(contact, title, start);
        v.setScheduledEnd(start.plusHours(1));
        v.setLocation(location);
        v.setCreatedAt(now);
        v.setUpdatedAt(now);
        visits.save(v);
    }
}
