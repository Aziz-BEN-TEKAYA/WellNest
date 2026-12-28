package tn.esprit.ms3.profile;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.ms3.dto.ActivityClearance;
import tn.esprit.ms3.dto.AllergyRequest;
import tn.esprit.ms3.dto.AppointmentRequest;
import tn.esprit.ms3.dto.ExportRecord;
import tn.esprit.ms3.dto.LatestMeasurement;
import tn.esprit.ms3.dto.MeasurementRequest;
import tn.esprit.ms3.dto.ProfileRequest;
import tn.esprit.ms3.dto.TrendReport;
import tn.esprit.ms3.dto.TreatmentRequest;
import tn.esprit.ms3.dto.UserAllergies;

import java.util.List;

@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService service;

    // ---------- Profil ----------
    @PostMapping("/profiles")
    @ResponseStatus(HttpStatus.CREATED)
    public Profile createProfile(@Valid @RequestBody ProfileRequest req) { return service.create(req.toEntity()); }

    @GetMapping("/profiles")
    public List<Profile> allProfiles() { return service.findAll(); }

    @GetMapping("/profiles/{id}")
    public Profile getProfile(@PathVariable Long id) { return service.find(id); }

    @PutMapping("/profiles/{id}")
    public Profile updateProfile(@PathVariable Long id, @Valid @RequestBody ProfileRequest req) { return service.update(id, req.toEntity()); }

    @DeleteMapping("/profiles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProfile(@PathVariable Long id) { service.delete(id); }

    // ---------- Allergies ----------
    @PostMapping("/allergies")
    @ResponseStatus(HttpStatus.CREATED)
    public Allergy addAllergy(@RequestParam Long profileId, @Valid @RequestBody AllergyRequest req) { return service.addAllergy(profileId, req.toEntity()); }

    @GetMapping("/allergies")
    public List<Allergy> allergies(@RequestParam Long profileId) { return service.allergies(profileId); }

    @PutMapping("/allergies/{id}")
    public Allergy updateAllergy(@PathVariable Long id, @Valid @RequestBody AllergyRequest req) { return service.updateAllergy(id, req.toEntity()); }

    @DeleteMapping("/allergies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAllergy(@PathVariable Long id) { service.deleteAllergy(id); }

    // ---------- Traitements ----------
    @PostMapping("/treatments")
    @ResponseStatus(HttpStatus.CREATED)
    public Treatment addTreatment(@RequestParam Long profileId, @Valid @RequestBody TreatmentRequest req) { return service.addTreatment(profileId, req.toEntity()); }

    @GetMapping("/treatments")
    public List<Treatment> treatments(@RequestParam Long profileId) { return service.treatments(profileId); }

    @PutMapping("/treatments/{id}")
    public Treatment updateTreatment(@PathVariable Long id, @Valid @RequestBody TreatmentRequest req) { return service.updateTreatment(id, req.toEntity()); }

    @DeleteMapping("/treatments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTreatment(@PathVariable Long id) { service.deleteTreatment(id); }

    // ---------- Rendez-vous ----------
    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public Appointment addAppointment(@RequestParam Long profileId, @Valid @RequestBody AppointmentRequest req) { return service.addAppointment(profileId, req.toEntity()); }

    @GetMapping("/appointments")
    public List<Appointment> appointments(@RequestParam Long profileId) { return service.appointments(profileId); }

    @PutMapping("/appointments/{id}")
    public Appointment updateAppointment(@PathVariable Long id, @Valid @RequestBody AppointmentRequest req) { return service.updateAppointment(id, req.toEntity()); }

    @DeleteMapping("/appointments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAppointment(@PathVariable Long id) { service.deleteAppointment(id); }

    // ---------- Mesures ----------
    @PostMapping("/measurements")
    @ResponseStatus(HttpStatus.CREATED)
    public Measurement addMeasurement(@RequestParam Long profileId, @Valid @RequestBody MeasurementRequest req) { return service.addMeasurement(profileId, req.toEntity()); }

    @GetMapping("/measurements")
    public List<Measurement> measurements(@RequestParam Long profileId,
                                          @RequestParam(required = false) MeasurementType type) {
        return service.measurements(profileId, type);
    }

    @DeleteMapping("/measurements/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMeasurement(@PathVariable Long id) { service.deleteMeasurement(id); }

    // ---------- Tendances et alertes ----------
    @GetMapping("/measurements/trends")
    public List<TrendReport> trends(@RequestParam Long profileId,
                                    @RequestParam(required = false) MeasurementType type,
                                    @RequestParam(defaultValue = "30") int days) {
        return service.trends(profileId, type, days);
    }

    @GetMapping("/alerts")
    public List<Alert> alerts(@RequestParam Long profileId) { return service.alerts(profileId); }

    // ---------- Donnees lues par MS7 ----------
    @GetMapping("/export/ai")
    public List<ExportRecord> exportForAi() { return service.exportForAi(); }

    // ---------- Communication synchrone : appelee par MS1, MS2 et MS6 (Feign) ----------
    // S1 : allergies du senior (MS1 Nutrition)
    @GetMapping("/profiles/user/{userId}/allergies")
    public UserAllergies userAllergies(@PathVariable String userId) { return service.allergiesOfUser(userId); }

    // S2 : feu vert pour l'activite (MS2 Physical Activity)
    @GetMapping("/profiles/user/{userId}/activity-clearance")
    public ActivityClearance activityClearance(@PathVariable String userId) { return service.activityClearance(userId); }

    // S3 : derniere mesure d'un type, par exemple WEIGHT (MS6 Equipment Store)
    @GetMapping("/profiles/user/{userId}/measurements/latest")
    public LatestMeasurement latestMeasurement(@PathVariable String userId, @RequestParam MeasurementType type) {
        return service.latestMeasurement(userId, type);
    }
}