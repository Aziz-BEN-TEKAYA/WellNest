
package tn.esprit.ms3.profile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import tn.esprit.ms3.dto.HealthWeather;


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

    // ================== METEO DE SANTE ==================

    @Operation(summary = "Consulter la météo de santé sur 7 jours")
    @ApiResponse(responseCode = "200", description = "Météo calculée")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @GetMapping("/profiles/{id}/weather")
    public HealthWeather healthWeather(@PathVariable Long id) {
        return service.healthWeather(id);
    }


    // ================== PROFIL ==================

    @Operation(summary = "Créer un profil")
    @ApiResponse(responseCode = "201", description = "Profil créé")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @PostMapping("/profiles")
    @ResponseStatus(HttpStatus.CREATED)
    public Profile createProfile(
            @Valid @RequestBody ProfileRequest req) {
        return service.create(req.toEntity());
    }

    @Operation(summary = "Afficher tous les profils")
    @ApiResponse(responseCode = "200", description = "Liste des profils")
    @GetMapping("/profiles")
    public List<Profile> allProfiles() {
        return service.findAll();
    }

    @Operation(summary = "Rechercher un profil par ID")
    @ApiResponse(responseCode = "200", description = "Profil trouvé")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @GetMapping("/profiles/{id}")
    public Profile getProfile(@PathVariable Long id) {
        return service.find(id);
    }

    @Operation(summary = "Modifier un profil")
    @ApiResponse(responseCode = "200", description = "Profil modifié")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @PutMapping("/profiles/{id}")
    public Profile updateProfile(
            @PathVariable Long id,
            @Valid @RequestBody ProfileRequest req) {
        return service.update(id, req.toEntity());
    }

    @Operation(summary = "Supprimer un profil")
    @ApiResponse(responseCode = "204", description = "Profil supprimé")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @DeleteMapping("/profiles/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProfile(@PathVariable Long id) {
        service.delete(id);
    }

    // ================== ALLERGIES ==================

    @Operation(summary = "Ajouter une allergie")
    @ApiResponse(responseCode = "201", description = "Allergie ajoutée")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @PostMapping("/allergies")
    @ResponseStatus(HttpStatus.CREATED)
    public Allergy addAllergy(
            @RequestParam Long profileId,
            @Valid @RequestBody AllergyRequest req) {
        return service.addAllergy(profileId, req.toEntity());
    }

    @Operation(summary = "Afficher les allergies d'un profil")
    @ApiResponse(responseCode = "200", description = "Liste des allergies")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @GetMapping("/allergies")
    public List<Allergy> allergies(@RequestParam Long profileId) {
        return service.allergies(profileId);
    }

    @Operation(summary = "Modifier une allergie")
    @ApiResponse(responseCode = "200", description = "Allergie modifiée")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Allergie introuvable")
    @PutMapping("/allergies/{id}")
    public Allergy updateAllergy(
            @PathVariable Long id,
            @Valid @RequestBody AllergyRequest req) {
        return service.updateAllergy(id, req.toEntity());
    }

    @Operation(summary = "Supprimer une allergie")
    @ApiResponse(responseCode = "204", description = "Allergie supprimée")
    @ApiResponse(responseCode = "404", description = "Allergie introuvable")
    @DeleteMapping("/allergies/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAllergy(@PathVariable Long id) {
        service.deleteAllergy(id);
    }

    // ================== TRAITEMENTS ==================

    @Operation(summary = "Ajouter un traitement")
    @ApiResponse(responseCode = "201", description = "Traitement ajouté")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @PostMapping("/treatments")
    @ResponseStatus(HttpStatus.CREATED)
    public Treatment addTreatment(
            @RequestParam Long profileId,
            @Valid @RequestBody TreatmentRequest req) {
        return service.addTreatment(profileId, req.toEntity());
    }

    @Operation(summary = "Afficher les traitements d'un profil")
    @ApiResponse(responseCode = "200", description = "Liste des traitements")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @GetMapping("/treatments")
    public List<Treatment> treatments(@RequestParam Long profileId) {
        return service.treatments(profileId);
    }

    @Operation(summary = "Modifier un traitement")
    @ApiResponse(responseCode = "200", description = "Traitement modifié")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Traitement introuvable")
    @PutMapping("/treatments/{id}")
    public Treatment updateTreatment(
            @PathVariable Long id,
            @Valid @RequestBody TreatmentRequest req) {
        return service.updateTreatment(id, req.toEntity());
    }

    @Operation(summary = "Supprimer un traitement")
    @ApiResponse(responseCode = "204", description = "Traitement supprimé")
    @ApiResponse(responseCode = "404", description = "Traitement introuvable")
    @DeleteMapping("/treatments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTreatment(@PathVariable Long id) {
        service.deleteTreatment(id);
    }

    // ================== RENDEZ-VOUS ==================

    @Operation(summary = "Ajouter un rendez-vous")
    @ApiResponse(responseCode = "201", description = "Rendez-vous ajouté")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    public Appointment addAppointment(
            @RequestParam Long profileId,
            @Valid @RequestBody AppointmentRequest req) {
        return service.addAppointment(profileId, req.toEntity());
    }

    @Operation(summary = "Afficher les rendez-vous d'un profil")
    @ApiResponse(responseCode = "200", description = "Liste des rendez-vous")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @GetMapping("/appointments")
    public List<Appointment> appointments(@RequestParam Long profileId) {
        return service.appointments(profileId);
    }

    @Operation(summary = "Modifier un rendez-vous")
    @ApiResponse(responseCode = "200", description = "Rendez-vous modifié")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Rendez-vous introuvable")
    @PutMapping("/appointments/{id}")
    public Appointment updateAppointment(
            @PathVariable Long id,
            @Valid @RequestBody AppointmentRequest req) {
        return service.updateAppointment(id, req.toEntity());
    }

    @Operation(summary = "Supprimer un rendez-vous")
    @ApiResponse(responseCode = "204", description = "Rendez-vous supprimé")
    @ApiResponse(responseCode = "404", description = "Rendez-vous introuvable")
    @DeleteMapping("/appointments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAppointment(@PathVariable Long id) {
        service.deleteAppointment(id);
    }

    // ================== MESURES ==================

    @Operation(summary = "Ajouter une mesure médicale")
    @ApiResponse(responseCode = "201", description = "Mesure ajoutée")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @PostMapping("/measurements")
    @ResponseStatus(HttpStatus.CREATED)
    public Measurement addMeasurement(
            @RequestParam Long profileId,
            @Valid @RequestBody MeasurementRequest req) {
        return service.addMeasurement(profileId, req.toEntity());
    }

    @Operation(summary = "Afficher les mesures d'un profil")
    @ApiResponse(responseCode = "200", description = "Liste des mesures")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @GetMapping("/measurements")
    public List<Measurement> measurements(
            @RequestParam Long profileId,
            @RequestParam(required = false) MeasurementType type) {
        return service.measurements(profileId, type);
    }

    @Operation(summary = "Supprimer une mesure médicale")
    @ApiResponse(responseCode = "204", description = "Mesure supprimée")
    @ApiResponse(responseCode = "404", description = "Mesure introuvable")
    @DeleteMapping("/measurements/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMeasurement(@PathVariable Long id) {
        service.deleteMeasurement(id);
    }

    // ================== TENDANCES ET ALERTES ==================

    @Operation(summary = "Consulter les tendances médicales")
    @ApiResponse(responseCode = "200", description = "Tendances calculées")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @GetMapping("/measurements/trends")
    public List<TrendReport> trends(
            @RequestParam Long profileId,
            @RequestParam(required = false) MeasurementType type,
            @RequestParam(defaultValue = "30") int days) {
        return service.trends(profileId, type, days);
    }

    @Operation(summary = "Afficher les alertes médicales")
    @ApiResponse(responseCode = "200", description = "Liste des alertes")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @GetMapping("/alerts")
    public List<Alert> alerts(@RequestParam Long profileId) {
        return service.alerts(profileId);
    }

    // ================== EXPORT POUR MS7 ==================

    @Operation(summary = "Exporter les mesures pour le service AI")
    @ApiResponse(responseCode = "200", description = "Export des données effectué")
    @GetMapping("/export/ai")
    public List<ExportRecord> exportForAi() {
        return service.exportForAi();
    }

    // ================== COMMUNICATION SYNCHRONE ==================

    // S1 : MS1 Nutrition

    @Operation(summary = "Récupérer les allergies d'un utilisateur")
    @ApiResponse(responseCode = "200", description = "Allergies récupérées")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @GetMapping("/profiles/user/{userId}/allergies")
    public UserAllergies userAllergies(@PathVariable String userId) {
        return service.allergiesOfUser(userId);
    }

    // S2 : MS2 Physical Activity

    @Operation(summary = "Vérifier l'autorisation d'activité physique")
    @ApiResponse(responseCode = "200", description = "Statut d'activité récupéré")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    @GetMapping("/profiles/user/{userId}/activity-clearance")
    public ActivityClearance activityClearance(
            @PathVariable String userId) {
        return service.activityClearance(userId);
    }

    // S3 : MS6 Equipment Store

    @Operation(summary = "Récupérer la dernière mesure d'un utilisateur")
    @ApiResponse(responseCode = "200", description = "Dernière mesure récupérée")
    @ApiResponse(responseCode = "404", description = "Mesure introuvable")
    @GetMapping("/profiles/user/{userId}/measurements/latest")
    public LatestMeasurement latestMeasurement(
            @PathVariable String userId,
            @RequestParam MeasurementType type) {
        return service.latestMeasurement(userId, type);
    }
}
