package tn.esprit.ms5.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.dto.consent.ConsentHistoryResponse;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.exception.ResourceNotFoundException;
import tn.esprit.ms5.mapper.ConsentHistoryMapper;
import tn.esprit.ms5.repository.ConsentHistoryRepository;
import tn.esprit.ms5.repository.ContactRepository;

/**
 * Lecture seule de l'historique de consentement d'un contact. Ce service n'a aucune methode
 * d'ecriture : l'historique est alimente uniquement par ConsentRecorder.
 */
@Service
public class ConsentHistoryService {

    private final ContactRepository contactRepository;
    private final ConsentHistoryRepository historyRepository;
    private final ConsentHistoryMapper historyMapper;
    private final RetireeGuard retireeGuard;

    public ConsentHistoryService(ContactRepository contactRepository,
                                 ConsentHistoryRepository historyRepository,
                                 ConsentHistoryMapper historyMapper,
                                 RetireeGuard retireeGuard) {
        this.contactRepository = contactRepository;
        this.historyRepository = historyRepository;
        this.historyMapper = historyMapper;
        this.retireeGuard = retireeGuard;
    }

    /**
     * Historique de toutes les categories du contact, du plus recent au plus ancien.
     * La transaction englobe la conversion : le mapper lit la categorie via la permission
     * (chargement differe, open-in-view desactive).
     */
    @Transactional(readOnly = true)
    public List<ConsentHistoryResponse> list(Long contactId) {
        CurrentUser owner = retireeGuard.requireRetiree();
        Contact contact = contactRepository.findByIdAndOwnerId(contactId, owner.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Contact introuvable"));
        return historyRepository.findByPermissionContactIdOrderByOccurredAtDescIdDesc(contact.getId()).stream()
                .map(historyMapper::toResponse)
                .toList();
    }
}