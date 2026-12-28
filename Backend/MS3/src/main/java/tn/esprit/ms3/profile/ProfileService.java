package tn.esprit.ms3.profile;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms3.dto.ActivityClearance;
import tn.esprit.ms3.dto.ExportRecord;
import tn.esprit.ms3.dto.HealthWeather;
import tn.esprit.ms3.dto.LatestMeasurement;
import tn.esprit.ms3.dto.TrendReport;
import tn.esprit.ms3.dto.UserAllergies;
import tn.esprit.ms3.event.MeasurementToWatchEvent;
import tn.esprit.ms3.exception.ResourceNotFoundException;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class ProfileService {

    private final ProfileRepository repo;
    private final MeasurementRepository measurementRepo;
    private final ApplicationEventPublisher events;   // pour publier l'evenement Kafka apres le commit

    // =================== Profile ===================
    public Profile find(Long id) {
        return repo.findById(id).orElseThrow(() -> notFound("Profil", id));
    }

    public List<Profile> findAll() {
        return repo.findAll();
    }

    public Profile create(Profile p) {
        p.setId(null);
        return repo.save(p);
    }

    public Profile update(Long id, Profile in) {
        Profile p = find(id);
        p.setUserId(in.getUserId());
        p.setAntecedents(in.getAntecedents());
        return p;
    }

    public void delete(Long id) {
        repo.delete(find(id));
    }

    // =================== Allergy ===================
    public Allergy addAllergy(Long profileId, Allergy a) {
        Profile p = find(profileId);
        a.setId(null);
        a.setProfile(p);
        p.getAllergies().add(a);
        repo.flush();
        return a;
    }

    public List<Allergy> allergies(Long profileId) {
        return find(profileId).getAllergies();
    }

    public Allergy updateAllergy(Long id, Allergy in) {
        Profile p = repo.findByAllergies_Id(id).orElseThrow(() -> notFound("Allergie", id));
        Allergy a = p.getAllergies().stream().filter(x -> x.getId().equals(id)).findFirst()
                .orElseThrow(() -> notFound("Allergie", id));
        a.setName(in.getName());
        return a;
    }

    public void deleteAllergy(Long id) {
        Profile p = repo.findByAllergies_Id(id).orElseThrow(() -> notFound("Allergie", id));
        p.getAllergies().removeIf(x -> x.getId().equals(id));
    }

    // =================== Treatment ===================
    public Treatment addTreatment(Long profileId, Treatment t) {
        Profile p = find(profileId);
        t.setId(null);
        t.setProfile(p);
        p.getTreatments().add(t);
        repo.flush();
        return t;
    }

    public List<Treatment> treatments(Long profileId) {
        return find(profileId).getTreatments();
    }

    public Treatment updateTreatment(Long id, Treatment in) {
        Profile p = repo.findByTreatments_Id(id).orElseThrow(() -> notFound("Traitement", id));
        Treatment t = p.getTreatments().stream().filter(x -> x.getId().equals(id)).findFirst()
                .orElseThrow(() -> notFound("Traitement", id));
        t.setName(in.getName());
        t.setDosage(in.getDosage());
        t.setStartDate(in.getStartDate());
        t.setEndDate(in.getEndDate());
        return t;
    }

    public void deleteTreatment(Long id) {
        Profile p = repo.findByTreatments_Id(id).orElseThrow(() -> notFound("Traitement", id));
        p.getTreatments().removeIf(x -> x.getId().equals(id));
    }

    // =================== Appointment ===================
    public Appointment addAppointment(Long profileId, Appointment a) {
        Profile p = find(profileId);
        a.setId(null);
        a.setProfile(p);
        p.getAppointments().add(a);
        repo.flush();
        return a;
    }

    public List<Appointment> appointments(Long profileId) {
        return find(profileId).getAppointments();
    }

    public Appointment updateAppointment(Long id, Appointment in) {
        Profile p = repo.findByAppointments_Id(id).orElseThrow(() -> notFound("Rendez-vous", id));
        Appointment a = p.getAppointments().stream().filter(x -> x.getId().equals(id)).findFirst()
                .orElseThrow(() -> notFound("Rendez-vous", id));
        if (!in.getDateTime().equals(a.getDateTime())) {
            a.setReminderSent(false);       // nouvelle date : le rappel (@Scheduled) sera renvoye
        }
        a.setDateTime(in.getDateTime());
        a.setDoctorName(in.getDoctorName());
        a.setReason(in.getReason());
        return a;
    }

    public void deleteAppointment(Long id) {
        Profile p = repo.findByAppointments_Id(id).orElseThrow(() -> notFound("Rendez-vous", id));
        p.getAppointments().removeIf(x -> x.getId().equals(id));
    }

    // =================== Measurement (+ Alert) ===================
    public Measurement addMeasurement(Long profileId, Measurement m) {
        Profile p = find(profileId);
        m.setId(null);
        m.setProfile(p);
        if (m.getTimestamp() == null) m.setTimestamp(LocalDateTime.now());
        if (m.getUnit() == null || m.getUnit().isBlank()) {
            m.setUnit(switch (m.getType()) {
                case WEIGHT -> "kg";
                case GLYCEMIA -> "g/L";
                case BLOOD_PRESSURE -> null;
            });
        }

        m.setStatus(evaluate(p, m));
        if (m.getStatus() == MeasurementStatus.TO_WATCH) {
            Alert alert = new Alert();
            alert.setMessage("Valeur inhabituelle pour " + label(m) + " : " + m.getValue()
                    + (m.getUnit() != null ? " " + m.getUnit() : "")
                    + " (a surveiller, ce n'est pas un diagnostic)");
            alert.setDetectedAt(LocalDateTime.now());
            alert.setMeasurement(m);
            m.getAlerts().add(alert);
        }
        p.getMeasurements().add(m);
        repo.flush();                                   // l'id de la mesure est maintenant renseigne

        // A1 : evenement Kafka, envoye seulement si la transaction est validee
        if (m.getStatus() == MeasurementStatus.TO_WATCH) {
            events.publishEvent(new MeasurementToWatchEvent(
                    UUID.randomUUID().toString(), Instant.now(), p.getUserId(),
                    m.getId(), m.getType().name(), label(m),
                    m.getValue(), m.getUnit(), m.getTimestamp()));
        }
        return m;
    }

    public List<Measurement> measurements(Long profileId, MeasurementType type) {
        return find(profileId).getMeasurements().stream()
                .filter(m -> type == null || m.getType() == type)
                .sorted(Comparator.comparing(Measurement::getTimestamp).reversed())
                .toList();
    }

    public void deleteMeasurement(Long id) {
        Profile p = repo.findByMeasurements_Id(id).orElseThrow(() -> notFound("Mesure", id));
        p.getMeasurements().removeIf(x -> x.getId().equals(id));
    }

    public List<Alert> alerts(Long profileId) {
        return find(profileId).getMeasurements().stream()
                .flatMap(m -> m.getAlerts().stream())
                .sorted(Comparator.comparing(Alert::getDetectedAt).reversed())
                .toList();
    }

    // =================== Meteo de sante ===================
    /** Resume des 7 derniers jours : mesures a surveiller et prochain rendez-vous. */

    public HealthWeather healthWeather(Long profileId) {

        Profile p = find(profileId);

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime since = now.minusDays(7);

        List<Measurement> recentMeasurements = p.getMeasurements()
                .stream()
                .filter(m -> m.getTimestamp() != null)
                .filter(m -> !m.getTimestamp().isBefore(since))
                .filter(m -> !m.getTimestamp().isAfter(now))
                .toList();

        long watchedCount = recentMeasurements.stream()
                .filter(m -> m.getStatus() == MeasurementStatus.TO_WATCH)
                .count();

        String weatherCode;
        String title;
        String message;

        if (recentMeasurements.isEmpty()) {
            weatherCode = "FOG";
            title = "Brouillard";
            message = "Pas assez de données récentes.";
        } else if (watchedCount == 0) {
            weatherCode = "SUNNY";
            title = "Ciel dégagé";
            message = "Aucune mesure à surveiller.";
        } else if (watchedCount <= 2) {
            weatherCode = "CLOUDY";
            title = "Partiellement nuageux";
            message = "Certaines mesures nécessitent une attention.";
        } else {
            weatherCode = "WATCH";
            title = "Journée à surveiller";
            message = "Plusieurs mesures nécessitent une attention.";
        }

        Appointment nextAppointment = p.getAppointments()
                .stream()
                .filter(a -> a.getDateTime() != null)
                .filter(a -> !a.getDateTime().isBefore(now))
                .min(Comparator.comparing(Appointment::getDateTime))
                .orElse(null);

        String appointmentTitle = null;
        Long daysUntilAppointment = null;

        if (nextAppointment != null) {
            appointmentTitle = nextAppointment.getDoctorName() != null
                    ? nextAppointment.getDoctorName()
                    : nextAppointment.getReason();

            daysUntilAppointment = ChronoUnit.DAYS
                    .between(now.toLocalDate(),
                            nextAppointment.getDateTime().toLocalDate());
        }

        return new HealthWeather(
                weatherCode,
                title,
                message,
                watchedCount,
                7,
                appointmentTitle,
                daysUntilAppointment
        );
    }

    // =================== TrendReport ===================
    public List<TrendReport> trends(Long profileId, MeasurementType type, int days) {
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        return find(profileId).getMeasurements().stream()
                .filter(m -> !m.getTimestamp().isBefore(since))
                .filter(m -> type == null || m.getType() == type)
                .collect(Collectors.groupingBy(Measurement::getType))
                .entrySet().stream()
                .map(e -> {
                    List<Measurement> l = e.getValue().stream()
                            .sorted(Comparator.comparing(Measurement::getTimestamp)).toList();
                    double avg = l.stream().mapToDouble(Measurement::getValue).average().orElse(0);
                    double first = l.get(0).getValue();
                    double last = l.get(l.size() - 1).getValue();
                    double variation = first == 0 ? 0 : (last - first) / first * 100;
                    return new TrendReport(e.getKey(), round(avg), round(variation), days + " jours");
                })
                .toList();
    }

    // =================== Export pour MS7 ===================
    @Transactional(readOnly = true)
    public List<ExportRecord> exportForAi() {
        return repo.findAll().stream()
                .flatMap(p -> p.getMeasurements().stream()
                        .map(m -> new ExportRecord(p.getUserId(), m.getTimestamp(), m.getType().name(),
                                m.getValue(), m.getUnit(), m.getSource(), m.getQuality())))
                .toList();
    }

    // =================== Communication synchrone (lue par MS1, MS2, MS6) ===================
    private Profile profileOrThrow(String userId) {
        // findFirst : tolere les doublons crees pendant les tests (on prend le plus ancien profil)
        return repo.findFirstByUserIdOrderByIdAsc(userId).orElseThrow(() ->
                new ResourceNotFoundException("Aucun profil pour l'utilisateur " + userId));
    }

    /** Profil complet du senior (page « Ma sante » du front, qui ne connait que le userId). */
    @Transactional(readOnly = true)
    public Profile profileOfUser(String userId) {
        Profile p = profileOrThrow(userId);
        // collections chargees ici, dans la transaction (serialisation JSON ensuite)
        p.getAllergies().size();
        p.getTreatments().size();
        p.getAppointments().size();
        p.getMeasurements().forEach(m -> m.getAlerts().size());
        return p;
    }

    /** S1 : allergies du senior (appele par MS1 Nutrition). */
    @Transactional(readOnly = true)
    public UserAllergies allergiesOfUser(String userId) {
        Profile p = profileOrThrow(userId);
        return new UserAllergies(userId, p.getAllergies().stream().map(Allergy::getName).toList());
    }

    /** S2 : feu vert pour l'activite (appele par MS2 Physical Activity). */
    @Transactional(readOnly = true)
    public ActivityClearance activityClearance(String userId) {
        profileOrThrow(userId);                         // 404 si le senior n'a pas de profil
        LocalDateTime since = LocalDateTime.now().minusDays(7);
        List<String> reasons = measurementRepo.withStatusSince(userId, MeasurementStatus.TO_WATCH, since).stream()
                .map(m -> label(m) + " a surveiller (" + m.getValue()
                        + (m.getUnit() != null ? " " + m.getUnit() : "")
                        + ", mesuree le " + m.getTimestamp().toLocalDate() + ")")
                .toList();
        return new ActivityClearance(userId, reasons.isEmpty() ? "STABLE" : "TO_WATCH", reasons);
    }

    /** S3 : derniere mesure d'un type, par exemple WEIGHT (appele par MS6 Equipment Store). */
    @Transactional(readOnly = true)
    public LatestMeasurement latestMeasurement(String userId, MeasurementType type) {
        profileOrThrow(userId);                         // 404 si le senior n'a pas de profil
        return measurementRepo.latestOfType(userId, type, PageRequest.of(0, 1)).stream()
                .findFirst()
                .map(m -> new LatestMeasurement(m.getType(), m.getValue(), m.getUnit(), m.getTimestamp()))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucune mesure " + type + " pour l'utilisateur " + userId));
    }

    // =================== Utilitaires ===================
    private MeasurementStatus evaluate(Profile p, Measurement m) {
        double v = m.getValue();
        boolean watch = switch (m.getType()) {
            case BLOOD_PRESSURE -> v > 14 || v < 9;
            case GLYCEMIA -> v > 1.00 || v < 0.70;
            case WEIGHT -> {
                Optional<Measurement> prev = p.getMeasurements().stream()
                        .filter(x -> x.getType() == MeasurementType.WEIGHT)
                        .max(Comparator.comparing(Measurement::getTimestamp));
                yield prev.isPresent() && prev.get().getValue() != 0
                        && Math.abs(v - prev.get().getValue()) / prev.get().getValue() > 0.05;
            }
        };
        return watch ? MeasurementStatus.TO_WATCH : MeasurementStatus.STABLE;
    }

    static String label(Measurement m) {
        if (m.getName() != null && !m.getName().isBlank()) return m.getName();
        return switch (m.getType()) {
            case BLOOD_PRESSURE -> "Tension arterielle";
            case WEIGHT -> "Poids";
            case GLYCEMIA -> "Glycemie";
        };
    }

    private double round(double x) {
        return Math.round(x * 100.0) / 100.0;
    }

    private ResourceNotFoundException notFound(String what, Long id) {
        return new ResourceNotFoundException(what + " " + id + " introuvable");
    }
}