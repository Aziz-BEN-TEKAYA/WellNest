package tn.esprit.ms1.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms1.event.ActivitySessionCompletedEvent;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static tn.esprit.ms1.service.ServicesTestSupport.objectif;

/** A5 : evenement wellnest.activity.session-completed -> objectif d'eau adapte a l'effort. Sans broker Kafka. */
@SpringBootTest
@Transactional
class ActivityKafkaTests {

    @Autowired HydratationService hydratation;
    @Autowired ObjectifService objectifs;
    @Autowired RecommandationService recommandations;
    @Autowired JsonMapper jsonMapper;

    private static ActivitySessionCompletedEvent seance(String eventId, String user, String intensite, int minutes) {
        return new ActivitySessionCompletedEvent(eventId, user, 1L, "Aquagym", intensite, minutes);
    }

    @Test
    void quaranteCinqMinutesModerees_ajoutent750ml() {
        objectifs.creer(objectif("t-a5", 2000, 1500, LocalDate.now(), null));

        assertEquals(750.0, hydratation.adapterApresEffort(seance("e1", "t-a5", "MODERATE", 45)));

        assertEquals(2250.0, objectifs.lister("t-a5").get(0).getObjectifEau());
        assertTrue(recommandations.lister("t-a5").stream()
                .anyMatch(r -> "HYDRATATION".equals(r.getCategorie())));
    }

    @Test
    void coefficientsParIntensite() {
        assertEquals(250.0, HydratationService.eauSupplementaire(30, "LOW"));
        assertEquals(375.0, HydratationService.eauSupplementaire(30, "MODERATE"));
        assertEquals(1000.0, HydratationService.eauSupplementaire(60, "HIGH"));
        assertEquals(0.0, HydratationService.eauSupplementaire(0, "HIGH"));
    }

    @Test
    void memeEvenementRecuDeuxFoisEstApplique1Fois() {
        objectifs.creer(objectif("t-dup", 2000, 1500, LocalDate.now(), null));

        assertEquals(500.0, hydratation.adapterApresEffort(seance("dup-1", "t-dup", "LOW", 60)));
        assertEquals(0.0, hydratation.adapterApresEffort(seance("dup-1", "t-dup", "LOW", 60)));
        assertEquals(2000.0, objectifs.lister("t-dup").get(0).getObjectifEau());
    }

    @Test
    void sansObjectifActifRienNeChange() {
        assertEquals(0.0, hydratation.adapterApresEffort(seance("e-none", "t-sans-objectif", "HIGH", 60)));
    }

    @Test
    void lePayloadReelDeMs2EstLuEnIgnorantLesChampsInconnus() {
        String json = """
                {"eventId":"10c5816c-6230-4ea3-819f-55373b8e7052","occurredAt":"2026-12-14T08:54:56.454Z",
                 "userId":"1","sessionId":1,"activityType":"Aquagym","intensity":"MODERATE",
                 "startTime":"2026-12-14T09:00:00","durationMinutes":45,"distanceMeters":0.0,"perceivedEffort":4}
                """;
        ActivitySessionCompletedEvent e = jsonMapper.readValue(json, ActivitySessionCompletedEvent.class);
        assertEquals("1", e.userId());
        assertEquals("MODERATE", e.intensity());
        assertEquals(45, e.durationMinutes());
    }
}
