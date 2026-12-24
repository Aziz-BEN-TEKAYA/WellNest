package tn.esprit.ms3.profile;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.PageRequest;
import tn.esprit.ms3.audit.AccessLogRepository;
import tn.esprit.ms3.audit.AuditedRead;
import tn.esprit.ms3.config.HealthAccess;
import tn.esprit.ms3.dto.AccessLogEntry;
import tn.esprit.ms3.dto.ExportRecord;
import tn.esprit.ms3.dto.ActivityClearance;
import tn.esprit.ms3.dto.LatestMeasurement;
import tn.esprit.ms3.dto.UserAllergies;
import tn.esprit.ms3.dto.TrendReport;

import java.util.List;

@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService service;
    private final HealthAccess access;   // un senior n'accede qu'a son propre profil (voir HealthAccess)
    private final AccessLogRepository accessLogs;

    // ---------- Profil ----------
    @PostMapping("/profiles")
    @ResponseStatus(HttpStatus.CREATED)
    public Profile createProfile(@Valid @RequestBody Profile p) {
        access.requireUser(p.getUserId());
        return service.create(p);
    }

    /** Tous les profils : specialiste ou admin uniquement (voir SecurityConfig). */
    @GetMapping("/profiles")
    public List<Profile> allProfiles() { return service.findAll(); }

    @GetMapping("/profiles/{id}")
    @AuditedRead("Profil complet")
    public Profile getProfile(@PathVariable Long id) {
        access.requireProfile(id);
        return service.find(id);
    }

    /** Profil complet du senior : page « Ma sante » du front (qui ne connait que le userId). */
    @GetMapping("/profiles/user/{userId}")
    @AuditedRead("Profil complet")
    public Profile profileOfUser(@PathVariable String userId) {
        access.requireUser(userId);
        return service.profileOfUser(userId);
    }

    /** « Qui a consulte mon dossier » : les 30 derniers acces par d'autres personnes (journal AOP). */
    @GetMapping("/profiles/user/{userId}/access-log")
    public List<AccessLogEntry> accessLog(@PathVariable String userId) {
        access.requireSelf(userId);                      // le senior lui-meme (ou l'admin), pas l'aidant
        return accessLogs.byOthers(userId, PageRequest.of(0, 30)).stream()
                .map(l -> new AccessLogEntry(l.getActorId(), l.getActorRoles(), l.getResource(), l.isGranted(), l.getAccessedAt()))
                .toList();
    }

    @PutMapping("/profiles/{id}")
    public Profile updateProfile(@PathVariable Long id, @Valid @RequestBody Profile p) {
        access.requireProfile(id);
        access.requireUser(p.getUserId());   // on ne peut pas donner son profil a un autre senior
        return service.update(id, p);
    }

    @DeleteMapping("/profiles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProfile(@PathVariable Long id) {
        access.requireProfile(id);
        service.delete(id);
    }

    // ---------- Allergies ----------
    @PostMapping("/allergies")
    @ResponseStatus(HttpStatus.CREATED)
    public Allergy addAllergy(@RequestParam Long profileId, @Valid @RequestBody Allergy a) {
        access.requireProfile(profileId);
        return service.addAllergy(profileId, a);
    }

    @GetMapping("/allergies")
    @AuditedRead("Allergies")
    public List<Allergy> allergies(@RequestParam Long profileId) {
        access.requireProfile(profileId);
        return service.allergies(profileId);
    }

    @PutMapping("/allergies/{id}")
    public Allergy updateAllergy(@PathVariable Long id, @Valid @RequestBody Allergy a) {
        access.requireAllergy(id);
        return service.updateAllergy(id, a);
    }

    @DeleteMapping("/allergies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAllergy(@PathVariable Long id) {
        access.requireAllergy(id);
        service.deleteAllergy(id);
    }

    // ---------- Traitements ----------
    @PostMapping("/treatments")
    @ResponseStatus(HttpStatus.CREATED)
    public Treatment addTreatment(@RequestParam Long profileId, @Valid @RequestBody Treatment t) {
        access.requireProfile(profileId);
        return service.addTreatment(profileId, t);
    }

    @GetMapping("/treatments")
    @AuditedRead("Traitements")
    public List<Treatment> treatments(@RequestParam Long profileId) {
        access.requireProfile(profileId);
        return service.treatments(profileId);
    }

    @PutMapping("/treatments/{id}")
    public Treatment updateTreatment(@PathVariable Long id, @Valid @RequestBody Treatment t) {
        access.requireTreatment(id);
        return service.updateTreatment(id, t);
    }

    @DeleteMapping("/treatments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTreatment(@PathVariable Long id) {
        access.requireTreatment(id);
        service.deleteTreatment(id);
    }

    // ---------- Rendez-vous ----------
    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public Appointment addAppointment(@RequestParam Long profileId, @Valid @RequestBody Appointment a) {
        access.requireProfile(profileId);
        return service.addAppointment(profileId, a);
    }

    @GetMapping("/appointments")
    @AuditedRead("Rendez-vous")
    public List<Appointment> appointments(@RequestParam Long profileId) {
        access.requireProfile(profileId);
        return service.appointments(profileId);
    }

    @PutMapping("/appointments/{id}")
    public Appointment updateAppointment(@PathVariable Long id, @Valid @RequestBody Appointment a) {
        access.requireAppointment(id);
        return service.updateAppointment(id, a);
    }

    @DeleteMapping("/appointments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAppointment(@PathVariable Long id) {
        access.requireAppointment(id);
        service.deleteAppointment(id);
    }

    // ---------- Mesures ----------
    @PostMapping("/measurements")
    @ResponseStatus(HttpStatus.CREATED)
    public Measurement addMeasurement(@RequestParam Long profileId, @Valid @RequestBody Measurement m) {
        access.requireProfile(profileId);
        return service.addMeasurement(profileId, m);
    }

    @GetMapping("/measurements")
    @AuditedRead("Mesures")
    public List<Measurement> measurements(@RequestParam Long profileId,
                                          @RequestParam(required = false) MeasurementType type) {
        access.requireProfile(profileId);
        return service.measurements(profileId, type);
    }

    @DeleteMapping("/measurements/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMeasurement(@PathVariable Long id) {
        access.requireMeasurement(id);
        service.deleteMeasurement(id);
    }

    // ---------- Tendances et alertes ----------
    @GetMapping("/measurements/trends")
    @AuditedRead("Tendances des mesures")
    public List<TrendReport> trends(@RequestParam Long profileId,
                                    @RequestParam(required = false) MeasurementType type,
                                    @RequestParam(defaultValue = "30") int days) {
        access.requireProfile(profileId);
        return service.trends(profileId, type, days);
    }

    @GetMapping("/alerts")
    @AuditedRead("Alertes")
    public List<Alert> alerts(@RequestParam Long profileId) {
        access.requireProfile(profileId);
        return service.alerts(profileId);
    }

    // ---------- Donnees lues par MS7 (compte technique AI_ENGINE, voir SecurityConfig) ----------
    @GetMapping("/export/ai")
    public List<ExportRecord> exportForAi() { return service.exportForAi(); }


    // ---------- Communication synchrone : appelee par MS1, MS2 et MS6 (Feign, token du senior relaye) ----------
    // S1 : allergies du senior (MS1 Nutrition)
    @GetMapping("/profiles/user/{userId}/allergies")
    @AuditedRead("Allergies")
    public UserAllergies userAllergies(@PathVariable String userId) {
        access.requireUser(userId);
        return service.allergiesOfUser(userId);
    }

    // S2 : feu vert pour l'activite (MS2 Physical Activity)
    @GetMapping("/profiles/user/{userId}/activity-clearance")
    @AuditedRead("Feu vert pour l'activite")
    public ActivityClearance activityClearance(@PathVariable String userId) {
        access.requireUser(userId);
        return service.activityClearance(userId);
    }

    // S3 : derniere mesure d'un type, par exemple WEIGHT (MS6 Equipment Store)
    @GetMapping("/profiles/user/{userId}/measurements/latest")
    @AuditedRead("Derniere mesure")
    public LatestMeasurement latestMeasurement(@PathVariable String userId, @RequestParam MeasurementType type) {
        access.requireUser(userId);
        return service.latestMeasurement(userId, type);
    }
}
