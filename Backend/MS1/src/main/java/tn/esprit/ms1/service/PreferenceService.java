package tn.esprit.ms1.service;

import org.springframework.stereotype.Service;
import tn.esprit.ms1.entity.PreferenceAlimentaire;
import tn.esprit.ms1.entity.TypePreference;
import tn.esprit.ms1.exception.NotFoundException;
import tn.esprit.ms1.repository.PreferenceAlimentaireRepository;

import java.util.List;

/** F3.2 : gestion des preferences et restrictions alimentaires. */
@Service
public class PreferenceService {

    private final PreferenceAlimentaireRepository repo;

    public PreferenceService(PreferenceAlimentaireRepository repo) { this.repo = repo; }

    public PreferenceAlimentaire ajouter(PreferenceAlimentaire p) { return repo.save(p); }

    public List<PreferenceAlimentaire> lister(String utilisateurId, TypePreference type) {
        if (utilisateurId != null && type != null) return repo.findByUtilisateurIdAndType(utilisateurId, type);
        if (utilisateurId != null) return repo.findByUtilisateurId(utilisateurId);
        return repo.findAll();
    }

    public PreferenceAlimentaire trouver(String id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Preference", id));
    }

    public PreferenceAlimentaire modifier(String id, PreferenceAlimentaire nouvelle) {
        PreferenceAlimentaire p = trouver(id);
        p.setUtilisateurId(nouvelle.getUtilisateurId());
        p.setLibelle(nouvelle.getLibelle());
        p.setType(nouvelle.getType());
        p.setImportant(nouvelle.isImportant());
        p.setMotCle(nouvelle.getMotCle());
        return repo.save(p);
    }

    public void supprimer(String id) { repo.delete(trouver(id)); }
}
