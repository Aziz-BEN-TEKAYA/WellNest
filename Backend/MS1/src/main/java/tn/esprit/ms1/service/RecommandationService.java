package tn.esprit.ms1.service;

import tn.esprit.ms1.exception.NotFoundException;
import tn.esprit.ms1.entity.ObjectifNutritionnel;
import tn.esprit.ms1.entity.PreferenceAlimentaire;
import tn.esprit.ms1.entity.Recommandation;
import tn.esprit.ms1.entity.Repas;
import tn.esprit.ms1.entity.SuiviHydratation;
import tn.esprit.ms1.entity.TypePreference;
import tn.esprit.ms1.repository.ObjectifNutritionnelRepository;
import tn.esprit.ms1.repository.PreferenceAlimentaireRepository;
import tn.esprit.ms1.repository.RecommandationRepository;
import tn.esprit.ms1.repository.RepasRepository;
import tn.esprit.ms1.repository.SuiviHydratationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Recommandations par regles simples et explicables (pas de diagnostic) :
 * une seule recommandation par utilisateur, par categorie et par jour (HYDRATATION, NUTRITION, RESTRICTION).
 * Elle est mise a jour quand la journee evolue, ou supprimee quand elle n'a plus lieu d'etre.
 */
@Service
public class RecommandationService {

    static final String HYDRATATION = "HYDRATATION";
    static final String NUTRITION = "NUTRITION";
    static final String RESTRICTION = "RESTRICTION";

    private final RecommandationRepository repo;
    private final ObjectifNutritionnelRepository objectifs;
    private final RepasRepository repas;
    private final SuiviHydratationRepository eau;
    private final PreferenceAlimentaireRepository preferences;

    public RecommandationService(RecommandationRepository repo, ObjectifNutritionnelRepository objectifs,
                                 RepasRepository repas, SuiviHydratationRepository eau,
                                 PreferenceAlimentaireRepository preferences) {
        this.repo = repo;
        this.objectifs = objectifs;
        this.repas = repas;
        this.eau = eau;
        this.preferences = preferences;
    }

    /**
     * genererRecommandation() du diagramme de classes :
     * compare la journee (repas + eau) a l'objectif actif et aux restrictions declarees.
     */
    @Transactional
    public void genererRecommandation(String utilisateurId) {
        LocalDate today = LocalDate.now();
        List<Repas> repasDuJour = repas.findByUtilisateurIdAndDate(utilisateurId, today);

        // Restrictions : independantes de l'objectif.
        String alerte = alerteRestrictions(utilisateurId, repasDuJour);
        majOuSupprimer(utilisateurId, RESTRICTION, alerte, today);

        ObjectifNutritionnel objectif = objectifs
                .findFirstByUtilisateurIdAndStatut(utilisateurId, "ACTIF").orElse(null);
        if (objectif == null) return;

        double calories = repasDuJour.stream().mapToDouble(Repas::getCaloriesTotales).sum();
        double eauMl = eau.findByUtilisateurIdAndDate(utilisateurId, today).stream()
                .mapToDouble(SuiviHydratation::getQuantiteEau).sum();

        String conseilEau = eauMl < objectif.getObjectifEau()
                ? "Il vous reste " + Math.round(objectif.getObjectifEau() - eauMl)
                + " ml d'eau a boire pour atteindre votre objectif du jour."
                : null;
        majOuSupprimer(utilisateurId, HYDRATATION, conseilEau, today);

        String conseilCalories = null;
        if (calories < objectif.getObjectifCalories()) {
            conseilCalories = "Il vous reste " + Math.round(objectif.getObjectifCalories() - calories)
                    + " kcal a consommer aujourd'hui : pensez a un repas equilibre.";
        } else if (calories > objectif.getObjectifCalories()) {
            conseilCalories = "Votre objectif calorique est depasse de "
                    + Math.round(calories - objectif.getObjectifCalories()) + " kcal : privilegiez un diner leger.";
        }
        majOuSupprimer(utilisateurId, NUTRITION, conseilCalories, today);
    }

    /** Formulation prudente : un rappel de verification, jamais un diagnostic. */
    private String alerteRestrictions(String utilisateurId, List<Repas> repasDuJour) {
        List<PreferenceAlimentaire> restrictions =
                preferences.findByUtilisateurIdAndType(utilisateurId, TypePreference.RESTRICTION);
        List<String> messages = new ArrayList<>();
        for (PreferenceAlimentaire r : restrictions) {
            if (r.getMotCle() == null) continue;
            String mot = r.getMotCle().toLowerCase(Locale.ROOT);
            boolean present = repasDuJour.stream()
                    .flatMap(m -> m.getAliments().stream())
                    .anyMatch(a -> a.getNom() != null && a.getNom().toLowerCase(Locale.ROOT).contains(mot));
            if (present) {
                messages.add("« " + r.getMotCle() + " » figure dans vos repas alors que vous avez indique : "
                        + r.getLibelle() + ".");
            }
        }
        if (messages.isEmpty()) return null;
        String texte = "Pensez a verifier : " + String.join(" ", messages);
        return texte.length() > 500 ? texte.substring(0, 497) + "..." : texte;
    }

    /** Cree (ou met a jour) la recommandation du jour d'une categorie, a la demande d'un autre service. */
    @Transactional
    public void enregistrer(String utilisateurId, String categorie, String contenu) {
        majOuSupprimer(utilisateurId, categorie, contenu, LocalDate.now());
    }

    private void majOuSupprimer(String utilisateurId, String categorie, String contenu, LocalDate date) {
        var existante = repo.findFirstByUtilisateurIdAndCategorieAndDateCreation(utilisateurId, categorie, date);
        if (contenu == null) {
            existante.ifPresent(repo::delete);
            return;
        }
        Recommandation r = existante.orElseGet(Recommandation::new);
        r.setUtilisateurId(utilisateurId);
        r.setCategorie(categorie);
        r.setContenu(contenu);
        r.setDateCreation(date);
        repo.save(r);
    }

    @Transactional
    public List<Recommandation> lister(String utilisateurId) {
        if (utilisateurId == null) return repo.findAll();
        genererRecommandation(utilisateurId);
        return repo.findByUtilisateurId(utilisateurId);
    }

    public Recommandation trouver(String id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Recommandation", id));
    }
}
