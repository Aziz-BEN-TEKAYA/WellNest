package tn.esprit.ms5.service;

import java.time.Instant;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.ms5.entity.ConsentHistory;
import tn.esprit.ms5.entity.SharingPermission;
import tn.esprit.ms5.entity.enums.ConsentAction;
import tn.esprit.ms5.repository.ConsentHistoryRepository;
import tn.esprit.ms5.repository.SharingPermissionRepository;

/**
 * Seul endroit qui change l'etat d'une permission. Chaque changement ecrit la ligne
 * ConsentHistory correspondante DANS LA MEME TRANSACTION : si l'ecriture de l'historique
 * echoue, la permission est annulee aussi.
 * Ne verifie ni le role ni la propriete du contact : c'est le role des services appelants.
 */
@Component
public class ConsentRecorder {

    private final SharingPermissionRepository permissionRepository;
    private final ConsentHistoryRepository historyRepository;

    public ConsentRecorder(SharingPermissionRepository permissionRepository,
                           ConsentHistoryRepository historyRepository) {
        this.permissionRepository = permissionRepository;
        this.historyRepository = historyRepository;
    }

    /** Accorde la permission (nouvelle ou deja revoquee) et trace l'octroi. */
    @Transactional
    public void grant(SharingPermission permission, String performedBy, Instant now) {
        permission.setGranted(true);
        permission.setGrantedAt(now);
        permission.setRevokedAt(null);
        permission.setUpdatedAt(now);
        SharingPermission saved = permissionRepository.saveAndFlush(permission);
        historyRepository.save(new ConsentHistory(saved, ConsentAction.GRANTED, now, performedBy));
    }

    /** Revoque la permission et trace la revocation. */
    @Transactional
    public void revoke(SharingPermission permission, String performedBy, Instant now) {
        permission.setGranted(false);
        permission.setRevokedAt(now);
        permission.setUpdatedAt(now);
        SharingPermission saved = permissionRepository.saveAndFlush(permission);
        historyRepository.save(new ConsentHistory(saved, ConsentAction.REVOKED, now, performedBy));
    }
}