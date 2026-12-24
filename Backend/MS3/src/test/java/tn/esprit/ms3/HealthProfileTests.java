package tn.esprit.ms3;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.mockito.ArgumentMatchers;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.ms3.event.MeasurementEventsKafkaPublisher;
import tn.esprit.ms3.profile.*;
import tn.esprit.ms3.scheduler.AppointmentReminderJob;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Metier de MS3 : communications S1, S2, S3, evaluation des mesures, evenement A1, rappel des RDV. */
@SpringBootTest
@AutoConfigureMockMvc
class HealthProfileTests {

    @Autowired MockMvc mvc;
    @Autowired ProfileRepository repo;
    @Autowired AppointmentReminderJob reminders;
    @Autowired AppointmentRepository appointments;
    @MockitoBean KafkaTemplate<String, String> kafka;

    @AfterEach
    void clean() {
        repo.deleteAll();
    }

    private Profile profile(String userId) {
        Profile p = new Profile();
        p.setUserId(userId);
        p.setAntecedents("Operation du genou en 2019");
        Allergy a = new Allergy();
        a.setName("Arachide");
        a.setProfile(p);
        p.getAllergies().add(a);
        return repo.save(p);
    }

    private static Measurement measure(Profile p, MeasurementType type, double value, LocalDateTime at,
                                       MeasurementStatus status) {
        Measurement m = new Measurement();
        m.setType(type);
        m.setValue(value);
        m.setTimestamp(at);
        m.setStatus(status);
        m.setProfile(p);
        p.getMeasurements().add(m);
        return m;
    }

    private void addMeasurement(Long profileId, String json) throws Exception {
        mvc.perform(post("/api/health/measurements").param("profileId", profileId.toString())
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
    }

    // ---------- S1 : allergies (MS1) ----------
    @Test
    void s1AllergiesDuSenior() throws Exception {
        profile("s1");
        mvc.perform(get("/api/health/profiles/user/s1/allergies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("s1"))
                .andExpect(jsonPath("$.allergies", org.hamcrest.Matchers.contains("Arachide")));
        mvc.perform(get("/api/health/profiles/user/inconnu/allergies")).andExpect(status().isNotFound());
    }

    // ---------- S2 : feu vert pour l'activite (MS2), requete JPQL ----------
    @Test
    void s2MesureASurveillerRecenteDonneToWatch() throws Exception {
        Profile p = profile("s2");
        measure(p, MeasurementType.GLYCEMIA, 1.2, LocalDateTime.now().minusDays(2), MeasurementStatus.TO_WATCH);
        measure(p, MeasurementType.WEIGHT, 70, LocalDateTime.now().minusDays(20), MeasurementStatus.TO_WATCH);
        repo.save(p);

        mvc.perform(get("/api/health/profiles/user/s2/activity-clearance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TO_WATCH"))
                .andExpect(jsonPath("$.reasons", hasSize(1)))            // la mesure de 20 jours est ignoree
                .andExpect(jsonPath("$.reasons[0]", containsString("Glycemie")));
    }

    @Test
    void s2SansMesureASurveillerDonneStable() throws Exception {
        profile("stable");
        mvc.perform(get("/api/health/profiles/user/stable/activity-clearance"))
                .andExpect(jsonPath("$.status").value("STABLE"))
                .andExpect(jsonPath("$.reasons", empty()));
        mvc.perform(get("/api/health/profiles/user/inconnu/activity-clearance")).andExpect(status().isNotFound());
    }

    // ---------- S3 : derniere mesure (MS6), requete JPQL ----------
    @Test
    void s3DerniereMesureDuType() throws Exception {
        Profile p = profile("s3");
        measure(p, MeasurementType.WEIGHT, 80, LocalDateTime.now().minusDays(10), MeasurementStatus.STABLE);
        measure(p, MeasurementType.WEIGHT, 82.5, LocalDateTime.now().minusDays(1), MeasurementStatus.STABLE);
        measure(p, MeasurementType.GLYCEMIA, 0.9, LocalDateTime.now(), MeasurementStatus.STABLE);
        repo.save(p);

        mvc.perform(get("/api/health/profiles/user/s3/measurements/latest").param("type", "WEIGHT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.value").value(82.5));
        mvc.perform(get("/api/health/profiles/user/s3/measurements/latest").param("type", "TAILLE"))
                .andExpect(status().isBadRequest());
    }

    // ---------- Evaluation d'une mesure et evenement Kafka A1 ----------
    @Test
    void mesureInhabituelleCreeUneAlerteEtPublieA1() throws Exception {
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(new CompletableFuture<>());
        Long id = profile("a1").getId();

        addMeasurement(id, "{\"type\":\"GLYCEMIA\",\"value\":1.25,\"timestamp\":\"2026-12-24T08:00:00\"}");

        mvc.perform(get("/api/health/alerts").param("profileId", id.toString()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].message", containsString("Glycemie")));
        verify(kafka).send(eq(MeasurementEventsKafkaPublisher.TOPIC), eq("a1"), contains("\"type\":\"GLYCEMIA\""));
    }

    @Test
    void mesureNormaleNePublieRien() throws Exception {
        Long id = profile("normal").getId();
        addMeasurement(id, "{\"type\":\"GLYCEMIA\",\"value\":0.9}");

        mvc.perform(get("/api/health/measurements").param("profileId", id.toString()))
                .andExpect(jsonPath("$[0].status").value("STABLE"));
        mvc.perform(get("/api/health/alerts").param("profileId", id.toString())).andExpect(jsonPath("$", empty()));
        verifyNoInteractions(kafka);
    }

    // ---------- Profil complet par userId (page « Ma sante ») ----------
    @Test
    void profilCompletParUserId() throws Exception {
        profile("page");
        mvc.perform(get("/api/health/profiles/user/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("page"))
                .andExpect(jsonPath("$.allergies[0].name").value("Arachide"))
                .andExpect(jsonPath("$.antecedents").value("Operation du genou en 2019"));
        mvc.perform(get("/api/health/profiles/user/inconnu")).andExpect(status().isNotFound());
    }

    // ---------- @Scheduled : rappel des rendez-vous ----------
    @Test
    void rappelEnvoyeUneSeuleFoisPourLesRdvDuJour() {
        Profile p = profile("rdv");
        LocalDate demain = LocalDate.now().plusDays(1);
        p.getAppointments().add(rdv(p, demain.atTime(10, 30)));
        p.getAppointments().add(rdv(p, demain.plusDays(1).atTime(9, 0)));
        repo.save(p);

        assertThat(reminders.remindFor(demain)).isEqualTo(1);
        assertThat(reminders.remindFor(demain)).isZero();               // deja rappele

        assertThat(appointments.findAll()).extracting(Appointment::getReminderSent)
                .containsExactlyInAnyOrder(true, false);                // le RDV du surlendemain attend
    }

    private static Appointment rdv(Profile p, LocalDateTime at) {
        Appointment a = new Appointment();
        a.setDateTime(at);
        a.setDoctorName("Dr Ben Ali");
        a.setReason("Controle");
        a.setProfile(p);
        return a;
    }
}
