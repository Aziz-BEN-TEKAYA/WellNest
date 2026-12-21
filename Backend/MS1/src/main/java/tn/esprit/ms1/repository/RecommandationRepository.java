package tn.esprit.ms1.repository;

import tn.esprit.ms1.entity.Recommandation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RecommandationRepository extends JpaRepository<Recommandation, String> {
    List<Recommandation> findByUtilisateurId(String utilisateurId);
    boolean existsByUtilisateurIdAndContenuAndDateCreation(String utilisateurId, String contenu, LocalDate date);
    Optional<Recommandation> findFirstByUtilisateurIdAndCategorieAndDateCreation(String utilisateurId,
                                                                                String categorie, LocalDate date);
}
