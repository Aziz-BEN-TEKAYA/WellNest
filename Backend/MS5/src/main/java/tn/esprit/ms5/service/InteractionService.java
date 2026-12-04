package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.dto.interaction.InteractionCreateRequest;
import tn.esprit.ms5.dto.interaction.InteractionResponse;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.Interaction;
import tn.esprit.ms5.exception.BadRequestException;
import tn.esprit.ms5.exception.ConflictException;
import tn.esprit.ms5.exception.ResourceNotFoundException;
import tn.esprit.ms5.mapper.InteractionMapper;
import tn.esprit.ms5.repository.ContactRepository;
import tn.esprit.ms5.repository.InteractionRepository;

/**
 * Echanges sociaux reellement effectues, saisis a la main (source MANUAL). Les interactions derivees
 * d'une visite terminee sont creees par VisitService. Une interaction n'est jamais modifiee ni
 * supprimee, et reste consultable meme si le contact est desactive.
 */
@Service
public class InteractionService {

    private final InteractionRepository interactionRepository;
    private final ContactRepository contactRepository;
    private final InteractionMapper interactionMapper;
    private final RetireeGuard retireeGuard;
    private final Clock clock;

    public InteractionService(InteractionRepository interactionRepository,
                              ContactRepository contactRepository,
                              InteractionMapper interactionMapper,
                              RetireeGuard retireeGuard,
                              Clock clock) {
        this.interactionRepository = interactionRepository;
        this.contactRepository = contactRepository;
        this.interactionMapper = interactionMapper;
        this.retireeGuard = retireeGuard;
        this.clock = clock;
    }

    @Transactional
    public InteractionResponse create(Long contactId, InteractionCreateRequest request) {
        CurrentUser owner = retireeGuard.requireRetiree();
        Contact contact = findOwnedContact(contactId, owner.userId());
        if (!contact.isActive()) {
            throw new ConflictException("Impossible d'enregistrer une interaction avec un contact desactive");
        }
        if (request.occurredAt().isAfter(LocalDateTime.now(clock))) {
            throw new BadRequestException("Une interaction effectuee ne peut pas etre datee dans le futur");
        }
        Interaction interaction = interactionMapper.toManualEntity(request, owner.userId(), contact,
                Instant.now(clock));
        return interactionMapper.toResponse(interactionRepository.saveAndFlush(interaction));
    }

    /** Historique d'un contact (meme desactive), de la plus recente a la plus ancienne. Periode [from, to[ facultative. */
    @Transactional(readOnly = true)
    public List<InteractionResponse> listByContact(Long contactId, LocalDateTime from, LocalDateTime to) {
        CurrentUser owner = retireeGuard.requireRetiree();
        Contact contact = findOwnedContact(contactId, owner.userId());
        DateRange range = DateRange.of(from, to);
        return interactionRepository.search(contact.getId(), owner.userId(), range.from(), range.to()).stream()
                .map(interactionMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public InteractionResponse get(Long id) {
        CurrentUser owner = retireeGuard.requireRetiree();
        Interaction interaction = interactionRepository.findByIdAndOwnerId(id, owner.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Interaction introuvable"));
        return interactionMapper.toResponse(interaction);
    }

    private Contact findOwnedContact(Long contactId, String ownerId) {
        return contactRepository.findByIdAndOwnerId(contactId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Contact introuvable"));
    }
}