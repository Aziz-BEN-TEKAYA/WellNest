package tn.esprit.ms3.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms3.profile.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Donnees de demonstration pour le senior de test du realm Keycloak (sub fixe), creees seulement
 * si son profil n'existe pas. Elles alimentent aussi les autres services : allergie « Arachide »
 * (MS1 refuse le repas), glycemie a surveiller (MS2 propose une activite douce), poids (MS6).
 * wellnest.demo-data.enabled=false les coupe (tests, production).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "wellnest.demo-data.enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataInitializer implements CommandLineRunner {

    static final String DEMO_SENIOR = "6f1c2a3e-0001-4a1b-9c1d-000000000001";

    private final ProfileRepository profiles;

    @Override
    @Transactional
    public void run(String... args) {
        if (profiles.findFirstByUserIdOrderByIdAsc(DEMO_SENIOR).isPresent()) {
            return;
        }
        Profile p = new Profile();
        p.setUserId(DEMO_SENIOR);
        p.setAntecedents("Tension élevée depuis 2015\nOpération du genou en 2019");

        allergy(p, "Arachide");
        allergy(p, "Pénicilline");
        treatment(p, "Comprimé pour la tension", "1 le matin");
        treatment(p, "Vitamine D", "1 fois par semaine");

        LocalDate today = LocalDate.now();
        double[] systolic = {12.5, 13, 12, 12.5, 13, 12.5, 12};
        for (int i = 0; i < systolic.length; i++) {
            measure(p, MeasurementType.BLOOD_PRESSURE, systolic[i], "cmHg",
                    today.minusDays(6 - i).atTime(8, 0), MeasurementStatus.STABLE);
        }
        measure(p, MeasurementType.WEIGHT, 82.5, "kg", today.minusDays(3).atTime(7, 30), MeasurementStatus.STABLE);
        measure(p, MeasurementType.GLYCEMIA, 0.95, "g/L", today.minusDays(5).atTime(7, 45), MeasurementStatus.STABLE);
        Measurement glycemia = measure(p, MeasurementType.GLYCEMIA, 1.12, "g/L",
                today.minusDays(1).atTime(7, 45), MeasurementStatus.TO_WATCH);
        Alert alert = new Alert();
        alert.setMessage("Valeur inhabituelle pour Glycemie : 1.12 g/L (a surveiller, ce n'est pas un diagnostic)");
        alert.setDetectedAt(glycemia.getTimestamp());
        alert.setMeasurement(glycemia);
        glycemia.getAlerts().add(alert);

        appointment(p, today.plusDays(1).atTime(LocalTime.of(10, 30)), "Médecin généraliste", "Contrôle de la tension");
        appointment(p, today.plusDays(8).atTime(LocalTime.of(9, 0)), "Laboratoire", "Prise de sang, venir à jeun");

        profiles.save(p);
        log.info("Donnees de demonstration creees pour le senior de test");
    }

    private static void allergy(Profile p, String name) {
        Allergy a = new Allergy();
        a.setName(name);
        a.setProfile(p);
        p.getAllergies().add(a);
    }

    private static void treatment(Profile p, String name, String dosage) {
        Treatment t = new Treatment();
        t.setName(name);
        t.setDosage(dosage);
        t.setStartDate(LocalDate.now().minusYears(1));
        t.setProfile(p);
        p.getTreatments().add(t);
    }

    private static Measurement measure(Profile p, MeasurementType type, double value, String unit,
                                       LocalDateTime at, MeasurementStatus status) {
        Measurement m = new Measurement();
        m.setType(type);
        m.setValue(value);
        m.setUnit(unit);
        m.setTimestamp(at);
        m.setSource("MANUAL");
        m.setQuality("GOOD");
        m.setStatus(status);
        m.setProfile(p);
        p.getMeasurements().add(m);
        return m;
    }

    private static void appointment(Profile p, LocalDateTime at, String doctor, String reason) {
        Appointment a = new Appointment();
        a.setDateTime(at);
        a.setDoctorName(doctor);
        a.setReason(reason);
        a.setProfile(p);
        p.getAppointments().add(a);
    }
}
