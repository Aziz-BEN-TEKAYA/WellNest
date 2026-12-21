package tn.esprit.ms1.repository;

import tn.esprit.ms1.entity.PreferenceAlimentaire;
import tn.esprit.ms1.entity.TypePreference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PreferenceAlimentaireRepository extends JpaRepository<PreferenceAlimentaire, String> {
    List<PreferenceAlimentaire> findByUtilisateurId(String utilisateurId);
    List<PreferenceAlimentaire> findByUtilisateurIdAndType(String utilisateurId, TypePreference type);
}
