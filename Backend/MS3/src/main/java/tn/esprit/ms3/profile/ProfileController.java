package tn.esprit.ms3.profile;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.PageRequest;
import tn.esprit.ms3.audit.AccessLogRepository;
import tn.esprit.ms3.audit.AuditedRead;
import tn.esprit.ms3.config.HealthAccess;
import tn.esprit.ms3.dto.AccessLogEntry;
import tn.esprit.ms3.dto.ActivityClearance;
import tn.esprit.ms3.dto.AllergyRequest;
import tn.esprit.ms3.dto.AppointmentRequest;
import tn.esprit.ms3.dto.ExportRecord;
import tn.esprit.ms3.dto.HealthWeather;
import tn.esprit.ms3.dto.LatestMeasurement;
import tn.esprit.ms3.dto.MeasurementRequest;
import tn.esprit.ms3.dto.ProfileRequest;
import tn.esprit.ms3.dto.TreatmentRequest;
import tn.esprit.ms3.dto.TrendReport;
import tn.esprit.ms3.dto.UserAllergies;

import java.util.List;

/**
 * Dossier de sante. Les corps de requete sont des DTO (jamais les entites : regle SonarCloud S4684).
 * Chaque endpoint verifie l'acces avec HealthAccess : un(e) retraite(e) n'accede qu'a son propre dossier.
 */
@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService service;
    private final HealthAccess access;   // un senior n'accede qu'a son propre profil (voir HealthAccess)
    private final AccessLogRepository accessLogs;

    // ---------- Profil ----------
    @Operation(summary = "Creer un profil")
    @PostMapping("/profiles")
    @ResponseStatus(HttpStatus.CREATED)
    public Profile createProfile(@Valid @RequestBody ProfileRequest req) {
        access.requireUser(req.userId());
        return service.create(req.toEntity());
    }

    /** Tous les profils : specialiste ou admin uniquement (voir SecurityConfig). */
    @Operation(summary = "Lister tous les profils (specialiste, admin)")
    @GetMapping("/profiles")
    public List<Profile> allProfiles() { return service.findAll(); }

    @Operation(summary = "Lire un profil par son id")
    @GetMapping("/profiles/{id}")
    @AuditedRead("Profil complet")
    public Profile getProfile(@PathVariable Long id) {
        access.requireProfile(id);
        return service.find(id);
    }

    /** Profil complet du senior : page « Ma sante » du front (qui ne connait que le userId). */
    @Operation(summary = "Lire le profil d'un(e) retraite(e) par son userId")
    @GetMapping("/profiles/user/{userId}")
    @AuditedRead("Profil complet")
    public Profile profileOfUser(@PathVariable String userId) {
        access.requireUser(userId);
        return service.profileOfUser(userId);
    }

    /** « Qui a consulte mon dossier » : les 30 derniers acces par d'autres personnes (journal AOP). */
    @Operation(summary = "Qui a consulte mon dossier (30 derniers acces)")
    @GetMapping("/profiles/user/{userId}/access-log")
    public List<AccessLogEntry> accessLog(@PathVariable String userId) {
        access.requireSelf(userId);                      // le senior lui-meme (ou l'admin), pas l'aidant
        return accessLogs.byOthers(userId, PageRequest.of(0, 30)).stream()
                .map(l -> new AccessLogEntry(l.getActorId(), l.getActorRoles(), l.getResource(), l.isGranted(), l.getAccessedAt()))
                .toList();
    }

    @Operation(summary = "Modifier un profil")
    @PutMapping("/profiles/{id}")
    public Profile updateProfile(@PathVariable Long id, @Valid @RequestBody ProfileRequest req) {
        access.requireProfile(id);
        access.requireUser(req.userId());   // on ne peut pas donner son profil a un autre senior
        return service.update(id, req.toEntity());
    }

    @Operation(summary = "Supprimer un profil")
    @DeleteMapping("/profiles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProfile(@PathVariable Long id) {
        access.requireProfile(id);
        service.delete(id);
    }

    // ---------- Meteo de sante ----------
    @Operation(summary = "Meteo de sante sur 7 jours (mesures a surveiller, prochain rendez-vous)")
    @GetMapping("/profiles/{id}/weather")
    @AuditedRead("Meteo de sante")
    public HealthWeather healthWeather(@PathVariable Long id) {
        access.requireProfile(id);
        return service.healthWeather(id);
    }

    // ---------- Allergies ----------
    @Operation(summary = "Ajouter une allergie")
    @PostMapping("/allergies")
    @ResponseStatus(HttpStatus.CREATED)
    public Allergy addAllergy(@RequestParam Long profileId, @Valid @RequestBody AllergyRequest req) {
        access.requireProfile(profileId);
        return service.addAllergy(profileId, req.toEntity());
    }

    @Operation(summary = "Lister les allergies d'un profil")
    @GetMapping("/allergies")
    @AuditedRead("Allergies")
    public List<Allergy> allergies(@RequestParam Long profileId) {
        access.requireProfile(profileId);
        return service.allergies(profileId);
    }

    @Operation(summary = "Modifier une allergie")
    @PutMapping("/allergies/{id}")
    public Allergy updateAllergy(@PathVariable Long id, @Valid @RequestBody AllergyRequest req) {
        access.requireAllergy(id);
        return service.updateAllergy(id, req.toEntity());
    }

    @Operation(summary = "Supprimer une allergie")
    @DeleteMapping("/allergies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAllergy(@PathVariable Long id) {
        access.requireAllergy(id);
        service.deleteAllergy(id);
    }

    // ---------- Traitements ----------
    @Operation(summary = "Ajouter un traitement")
    @PostMapping("/treatments")
    @ResponseStatus(HttpStatus.CREATED)
    public Treatment addTreatment(@RequestParam Long profileId, @Valid @RequestBody TreatmentRequest req) {
        access.requireProfile(profileId);
        return service.addTreatment(profileId, req.toEntity());
    }

    @Operation(summary = "Lister les traitements d'un profil")
    @GetMapping("/treatments")
    @AuditedRead("Traitements")
    public List<Treatment> treatments(@RequestParam Long profileId) {
        access.requireProfile(profileId);
        return service.treatments(profileId);
    }

    @Operation(summary = "Modifier un traitement")
    @PutMapping("/treatments/{id}")
    public Treatment updateTreatment(@PathVariable Long id, @Valid @RequestBody TreatmentRequest req) {
        access.requireTreatment(id);
        return service.updateTreatment(id, req.toEntity());
    }

    @Operation(summary = "Supprimer un traitement")
    @DeleteMapping("/treatments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTreatment(@PathVariable Long id) {
        access.requireTreatment(id);
        service.deleteTreatment(id);
    }

    // ---------- Rendez-vous ----------
    @Operation(summary = "Ajouter un rendez-vous")
    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public Appointment addAppointment(@RequestParam Long profileId, @Valid @RequestBody AppointmentRequest req) {
        access.requireProfile(profileId);
        return service.addAppointment(profileId, req.toEntity());
    }

    @Operation(summary = "Lister les rendez-vous d'un profil")
    @GetMapping("/appointments")
    @AuditedRead("Rendez-vous")
    public List<Appointment> appointments(@RequestParam Long profileId) {
        access.requireProfile(profileId);
        return service.appointments(profileId);
    }

    @Operation(summary = "Modifier un rendez-vous")
    @PutMapping("/appointments/{id}")
    public Appointment updateAppointment(@PathVariable Long id, @Valid @RequestBody AppointmentRequest req) {
        access.requireAppointment(id);
        return service.updateAppointment(id, req.toEntity());
    }

    @Operation(summary = "Supprimer un rendez-vous")
    @DeleteMapping("/appointments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAppointment(@PathVariable Long id) {
        access.requireAppointment(id);
        service.deleteAppointment(id);
    }

    // ---------- Mesures ----------
    @Operation(summary = "Ajouter une mesure (tension, poids, glycemie...)")
    @PostMapping("/measurements")
    @ResponseStatus(HttpStatus.CREATED)
    public Measurement addMeasurement(@RequestParam Long profileId, @Valid @RequestBody MeasurementRequest req) {
        access.requireProfile(profileId);
        return service.addMeasurement(profileId, req.toEntity());
    }

    @Operation(summary = "Lister les mesures d'un profil, d'un type si precise")
    @GetMapping("/measurements")
    @AuditedRead("Mesures")
    public List<Measurement> measurements(@RequestParam Long profileId,
                                          @RequestParam(required = false) MeasurementType type) {
        access.requireProfile(profileId);
        return service.measurements(profileId, type);
    }

    @Operation(summary = "Supprimer une mesure")
    @DeleteMapping("/measurements/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMeasurement(@PathVariable Long id) {
        access.requireMeasurement(id);
        service.deleteMeasurement(id);
    }

    // ---------- Tendances et alertes ----------
    @Operation(summary = "Tendances des mesures sur N jours")
    @GetMapping("/measurements/trends")
    @AuditedRead("Tendances des mesures")
    public List<TrendReport> trends(@RequestParam Long profileId,
                                    @RequestParam(required = false) MeasurementType type,
                                    @RequestParam(defaultValue = "30") int days) {
        access.requireProfile(profileId);
        return service.trends(profileId, type, days);
    }

    @Operation(summary = "Alertes du dossier")
    @GetMapping("/alerts")
    @AuditedRead("Alertes")
    public List<Alert> alerts(@RequestParam Long profileId) {
        access.requireProfile(profileId);
        return service.alerts(profileId);
    }

    // ---------- Donnees lues par MS7 (compte technique AI_ENGINE, voir SecurityConfig) ----------
    @Operation(summary = "Export pour l'AI Engine (compte technique)")
    @GetMapping("/export/ai")
    public List<ExportRecord> exportForAi() { return service.exportForAi(); }


    // ---------- Communication synchrone : appelee par MS1, MS2 et MS6 (Feign, token du senior relaye) ----------
    // S1 : allergies du senior (MS1 Nutrition)
    @Operation(summary = "S1 : allergies d'un(e) retraite(e), pour Nutrition")
    @GetMapping("/profiles/user/{userId}/allergies")
    @AuditedRead("Allergies")
    public UserAllergies userAllergies(@PathVariable String userId) {
        access.requireUser(userId);
        return service.allergiesOfUser(userId);
    }

    // S2 : feu vert pour l'activite (MS2 Physical Activity)
    @Operation(summary = "S2 : feu vert pour l'activite physique")
    @GetMapping("/profiles/user/{userId}/activity-clearance")
    @AuditedRead("Feu vert pour l'activite")
    public ActivityClearance activityClearance(@PathVariable String userId) {
        access.requireUser(userId);
        return service.activityClearance(userId);
    }

    // S3 : derniere mesure d'un type, par exemple WEIGHT (MS6 Equipment Store)
    @Operation(summary = "S3 : derniere mesure d'un type (ex. WEIGHT), pour la boutique")
    @GetMapping("/profiles/user/{userId}/measurements/latest")
    @AuditedRead("Derniere mesure")
    public LatestMeasurement latestMeasurement(@PathVariable String userId, @RequestParam MeasurementType type) {
        access.requireUser(userId);
        return service.latestMeasurement(userId, type);
    }
}
