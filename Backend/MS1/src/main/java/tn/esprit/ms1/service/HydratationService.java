package tn.esprit.ms1.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms1.entity.EvenementTraite;
import tn.esprit.ms1.entity.ObjectifNutritionnel;
import tn.esprit.ms1.event.ActivitySessionCompletedEvent;
import tn.esprit.ms1.repository.EvenementTraiteRepository;
import tn.esprit.ms1.entity.SuiviHydratation;
import tn.esprit.ms1.repository.ObjectifNutritionnelRepository;
import tn.esprit.ms1.repository.SuiviHydratationRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class HydratationService {

    private static final Logger log = LoggerFactory.getLogger(HydratationService.class);

    /** 250 ml d'eau par tranche (commencee) de 30 minutes d'effort. */
    static final double ML_PAR_TRANCHE = 250;
    static final int MINUTES_PAR_TRANCHE = 30;

    private final SuiviHydratationRepository repo;
    private final ObjectifNutritionnelRepository objectifs;
    private final EvenementTraiteRepository evenements;
    private final RecommandationService recommandations;

    public HydratationService(SuiviHydratationRepository repo, ObjectifNutritionnelRepository objectifs,
                              EvenementTraiteRepository evenements, RecommandationService recommandations) {
        this.repo = repo;
        this.objectifs = objectifs;
        this.evenements = evenements;
        this.recommandations = recommandations;
    }

    /** Coefficient de l'intensite : LOW x1, MODERATE x1,5, HIGH x2 (inconnue : x1). */
    static double coefficient(String intensite) {
        if (intensite == null) return 1.0;
        return switch (intensite.toUpperCase(Locale.ROOT)) {
            case "MODERATE" -> 1.5;
            case "HIGH" -> 2.0;
            default -> 1.0;
        };
    }

    /** Eau a ajouter apres une seance. Ex. 45 min MODERATE : 2 tranches x 250 x 1,5 = 750 ml. */
    static double eauSupplementaire(int dureeMinutes, String intensite) {
        if (dureeMinutes <= 0) return 0;
        int tranches = (dureeMinutes + MINUTES_PAR_TRANCHE - 1) / MINUTES_PAR_TRANCHE;
        return tranches * ML_PAR_TRANCHE * coefficient(intensite);
    }

    /**
     * Evenement Kafka « seance terminee » (MS2) : augmente l'objectifEau de l'objectif ACTIF
     * et cree une recommandation HYDRATATION. Un eventId deja traite est ignore.
     * @return la quantite d'eau ajoutee en ml (0 si rien n'a ete fait)
     */
    @Transactional
    public double adapterApresEffort(ActivitySessionCompletedEvent event) {
        if (event.userId() == null || event.durationMinutes() == null) {
            log.warn("Evenement seance incomplet ignore : {}", event);
            return 0;
        }
        if (event.eventId() != null) {
            if (evenements.existsById(event.eventId())) {
                log.info("Evenement {} deja traite, ignore", event.eventId());
                return 0;
            }
            evenements.save(new EvenementTraite(event.eventId()));
        }
        double ajout = eauSupplementaire(event.durationMinutes(), event.intensity());
        if (ajout <= 0) return 0;

        Optional<ObjectifNutritionnel> actif = objectifs.findFirstByUtilisateurIdAndStatut(event.userId(), "ACTIF");
        if (actif.isEmpty()) {
            log.info("Seance de {} : pas d'objectif ACTIF, hydratation inchangee", event.userId());
            return 0;
        }
        ObjectifNutritionnel objectif = actif.get();
        objectif.modifierObjectif(null, objectif.getObjectifEau() + ajout);
        objectifs.save(objectif);

        String activite = event.activityType() == null ? "Seance" : event.activityType();
        recommandations.enregistrer(event.userId(), "HYDRATATION",
                activite + " terminee (" + event.durationMinutes() + " min) : +" + Math.round(ajout)
                        + " ml ajoutes a votre objectif d'eau, soit " + Math.round(objectif.getObjectifEau()) + " ml.");
        log.info("Objectif d'eau de {} augmente de {} ml ({})", event.userId(), Math.round(ajout), activite);
        return ajout;
    }

    /** enregistrerConsommation() du diagramme de classes. */
    public SuiviHydratation enregistrerConsommation(SuiviHydratation s) {
        if (s.getDate() == null) s.setDate(LocalDate.now());
        return repo.save(s);
    }

    public List<SuiviHydratation> lister(String utilisateurId, LocalDate date) {
        if (utilisateurId != null && date != null) return repo.findByUtilisateurIdAndDate(utilisateurId, date);
        if (utilisateurId != null) return repo.findByUtilisateurId(utilisateurId);
        if (date != null) return repo.findByDate(date);
        return repo.findAll();
    }

    /** Bilan hydrique d'une journée : total bu, objectif et pourcentage atteint. */
    public Map<String, Object> bilan(String utilisateurId, LocalDate date) {
        LocalDate jour = date != null ? date : LocalDate.now();
        double total = repo.findByUtilisateurIdAndDate(utilisateurId, jour).stream()
                .mapToDouble(SuiviHydratation::getQuantiteEau).sum();
        Double objectif = objectifs.findFirstByUtilisateurIdAndStatut(utilisateurId, "ACTIF")
                .map(ObjectifNutritionnel::getObjectifEau).orElse(null);

        Map<String, Object> bilan = new LinkedHashMap<>();
        bilan.put("utilisateurId", utilisateurId);
        bilan.put("date", jour);
        bilan.put("totalEauMl", total);
        bilan.put("objectifEauMl", objectif);
        bilan.put("pourcentage", objectif == null ? null : Math.round(total / objectif * 1000) / 10.0);
        return bilan;
    }
}
