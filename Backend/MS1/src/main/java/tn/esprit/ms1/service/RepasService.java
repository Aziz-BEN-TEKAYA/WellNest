package tn.esprit.ms1.service;

import tn.esprit.ms1.client.HealthProfileClient;
import tn.esprit.ms1.client.UserAllergies;
import tn.esprit.ms1.entity.Aliment;
import tn.esprit.ms1.exception.AllergeneDetecteException;
import tn.esprit.ms1.exception.NotFoundException;
import tn.esprit.ms1.entity.Repas;
import tn.esprit.ms1.repository.RepasRepository;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

@Service
public class RepasService {

    static final String ALLERGENES = "ALLERGENES";

    private final RepasRepository repo;
    private final HealthProfileClient sante;
    private final RecommandationService recommandations;

    public RepasService(RepasRepository repo, HealthProfileClient sante, RecommandationService recommandations) {
        this.repo = repo;
        this.sante = sante;
        this.recommandations = recommandations;
    }

    /**
     * Appel Feign vers MS3 (profil sante) : refuse le repas s'il contient une allergie declaree (422).
     * Pas de profil : accepte. MS3 indisponible : accepte avec allergiesVerifiees = false
     * et une recommandation « Verifiez les allergenes de ce repas ».
     */
    private void verifierAllergies(Repas r) {
        if (r.getAliments() == null || r.getAliments().isEmpty()) {
            r.setAllergiesVerifiees(true);
            return;
        }
        UserAllergies profil;
        try {
            profil = sante.allergies(r.getUtilisateurId());
        } catch (RuntimeException e) {
            profil = new UserAllergies(r.getUtilisateurId(), List.of(), false);
        }
        if (profil == null || !profil.estVerifie()) {
            r.setAllergiesVerifiees(false);
            recommandations.enregistrer(r.getUtilisateurId(), ALLERGENES, "Verifiez les allergenes de ce repas");
            return;
        }
        for (Aliment a : r.getAliments()) {
            String nom = normaliser(a.getNom());
            for (String allergie : profil.allergies()) {
                String mot = normaliser(allergie);
                if (!mot.isBlank() && nom.contains(mot)) throw new AllergeneDetecteException(allergie);
            }
        }
        r.setAllergiesVerifiees(true);
    }

    /** Minuscules et sans accents : « Arachide » correspond a « beurre d'arachide ». */
    private static String normaliser(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).trim();
    }

    public Repas ajouter(Repas r) {
        verifierAllergies(r);
        r.calculerCalories();
        // save() renvoie une copie (l'id est deja rempli) : on y remet le champ non stocke en base
        Repas enregistre = repo.save(r);
        enregistre.setAllergiesVerifiees(r.getAllergiesVerifiees());
        return enregistre;
    }

    public List<Repas> lister(String utilisateurId, LocalDate date) {
        if (utilisateurId != null && date != null) return repo.findByUtilisateurIdAndDate(utilisateurId, date);
        if (utilisateurId != null) return repo.findByUtilisateurId(utilisateurId);
        if (date != null) return repo.findByDate(date);
        return repo.findAll();
    }

    public Repas trouver(String id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Repas", id));
    }

    public Repas modifier(String id, Repas nouveau) {
        Repas r = trouver(id);
        verifierAllergies(nouveau);
        r.setAllergiesVerifiees(nouveau.getAllergiesVerifiees());
        r.setUtilisateurId(nouveau.getUtilisateurId());
        r.setNom(nouveau.getNom());
        r.setType(nouveau.getType());
        r.setDate(nouveau.getDate());
        r.setAliments(nouveau.getAliments());
        r.calculerCalories();
        Repas enregistre = repo.save(r);
        enregistre.setAllergiesVerifiees(nouveau.getAllergiesVerifiees());
        return enregistre;
    }

    public void supprimer(String id) {
        repo.delete(trouver(id));
    }
}
