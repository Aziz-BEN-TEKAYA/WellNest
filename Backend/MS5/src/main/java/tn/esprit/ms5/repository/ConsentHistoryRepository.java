package tn.esprit.ms5.repository;

import java.util.List;

import org.springframework.data.repository.Repository;

import tn.esprit.ms5.entity.ConsentHistory;

/**
 * Volontairement base sur Repository (et non JpaRepository) : AJOUT SEUL.
 * Aucune methode de modification ni de suppression n'existe, meme par erreur.
 */
public interface ConsentHistoryRepository extends Repository<ConsentHistory, Long> {

    ConsentHistory save(ConsentHistory entry);

    List<ConsentHistory> findByPermissionIdOrderByOccurredAtDescIdDesc(Long permissionId);

    /** Historique de toutes les categories d'un contact (futur endpoint /contacts/{id}/consent-history). */
    List<ConsentHistory> findByPermissionContactIdOrderByOccurredAtDescIdDesc(Long contactId);
}
