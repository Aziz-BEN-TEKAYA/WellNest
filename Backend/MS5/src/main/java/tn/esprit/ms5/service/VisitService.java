package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.dto.visit.VisitCreateRequest;
import tn.esprit.ms5.dto.visit.VisitResponse;
import tn.esprit.ms5.dto.visit.VisitUpdateRequest;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.Interaction;
import tn.esprit.ms5.entity.Visit;
import tn.esprit.ms5.entity.enums.DataSource;
import tn.esprit.ms5.entity.enums.InteractionType;
import tn.esprit.ms5.entity.enums.VisitStatus;
import tn.esprit.ms5.exception.BadRequestException;
import tn.esprit.ms5.exception.ConflictException;
import tn.esprit.ms5.exception.ResourceNotFoundException;
import tn.esprit.ms5.mapper.VisitMapper;
import tn.esprit.ms5.repository.ContactRepository;
import tn.esprit.ms5.repository.InteractionRepository;
import tn.esprit.ms5.repository.VisitRepository;

/**
 * Visites planifiees avec un contact. Aucune suppression physique.
 * Une visite passee n'est jamais terminee automatiquement : c'est le retraite qui la marque
 * effectuee, ce qui cree alors UNE interaction derivee (source DERIVED) dans la meme transaction.
 */
@Service
public class VisitService {

    private final VisitRepository visitRepository;
    private final ContactRepository contactRepository;
    private final InteractionRepository interactionRepository;
    private final VisitMapper visitMapper;
    private final RetireeGuard retireeGuard;
    private final Clock clock;

    public VisitService(VisitRepository visitRepository,
                        ContactRepository contactRepository,
                        InteractionRepository interactionRepository,
                        VisitMapper visitMapper,
                        RetireeGuard retireeGuard,
                        Clock clock) {
        this.visitRepository = visitRepository;
        this.contactRepository = contactRepository;
        this.interactionRepository = interactionRepository;
        this.visitMapper = visitMapper;
        this.retireeGuard = retireeGuard;
        this.clock = clock;
    }

    @Transactional
    public VisitResponse create(Long contactId, VisitCreateRequest request) {
        CurrentUser owner = retireeGuard.requireRetiree();
        Contact contact = findOwnedContact(contactId, owner.userId());
        if (!contact.isActive()) {
            throw new ConflictException("Impossible de planifier une visite avec un contact desactive");
        }
        if (!request.scheduledStart().isAfter(LocalDateTime.now(clock))) {
            throw new BadRequestException("Une visite doit etre planifiee dans le futur");
        }
        Visit visit = visitMapper.toEntity(request, contact);
        Instant now = Instant.now(clock);
        visit.setCreatedAt(now);
        visit.setUpdatedAt(now);
        return visitMapper.toResponse(visitRepository.saveAndFlush(visit));
    }

    /** Visites d'un contact (meme desactive), du debut le plus proche au plus lointain. Periode [from, to[ facultative. */
    @Transactional(readOnly = true)
    public List<VisitResponse> listByContact(Long contactId, LocalDateTime from, LocalDateTime to) {
        CurrentUser owner = retireeGuard.requireRetiree();
        Contact contact = findOwnedContact(contactId, owner.userId());
        DateRange range = DateRange.of(from, to);
        return visitRepository.search(contact.getId(), owner.userId(), range.from(), range.to()).stream()
                .map(visitMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public VisitResponse get(Long id) {
        CurrentUser owner = retireeGuard.requireRetiree();
        return visitMapper.toResponse(findOwnedVisit(id, owner.userId()));
    }

    /** Modifie une visite PLANIFIEE d'un contact actif. Un nouveau debut doit etre dans le futur. */
    @Transactional
    public VisitResponse update(Long id, VisitUpdateRequest request) {
        CurrentUser owner = retireeGuard.requireRetiree();
        Visit visit = findOwnedVisit(id, owner.userId());
        if (visit.getStatus() != VisitStatus.PLANNED) {
            throw new ConflictException("Seule une visite planifiee peut etre modifiee");
        }
        if (!visit.getContact().isActive()) {
            throw new ConflictException("La visite d'un contact desactive ne peut pas etre modifiee");
        }
        boolean startChanged = !request.scheduledStart().equals(visit.getScheduledStart());
        if (startChanged && !request.scheduledStart().isAfter(LocalDateTime.now(clock))) {
            throw new BadRequestException("La nouvelle date de debut doit etre dans le futur");
        }
        visitMapper.updateEntity(request, visit);
        visit.setUpdatedAt(Instant.now(clock));
        return visitMapper.toResponse(visitRepository.saveAndFlush(visit));
    }

    /**
     * Annule une visite planifiee (meme si le contact est desactive). Deja annulee : aucune operation.
     * Une visite terminee ne peut pas etre annulee.
     */
    @Transactional
    public VisitResponse cancel(Long id) {
        CurrentUser owner = retireeGuard.requireRetiree();
        Visit visit = findOwnedVisit(id, owner.userId());
        if (visit.getStatus() == VisitStatus.CANCELLED) {
            return visitMapper.toResponse(visit);
        }
        if (visit.getStatus() == VisitStatus.COMPLETED) {
            throw new ConflictException("Une visite terminee ne peut pas etre annulee");
        }
        visit.setStatus(VisitStatus.CANCELLED);
        visit.setUpdatedAt(Instant.now(clock));
        return visitMapper.toResponse(visitRepository.saveAndFlush(visit));
    }

    /**
     * Marque une visite comme effectuee et cree l'interaction derivee (IN_PERSON, source DERIVED)
     * dans la meme transaction. Possible seulement apres le debut de la visite. Deja terminee :
     * aucune operation (pas de seconde interaction). Une visite annulee ne peut pas etre terminee.
     */
    @Transactional
    public VisitResponse complete(Long id) {
        CurrentUser owner = retireeGuard.requireRetiree();
        Visit visit = findOwnedVisit(id, owner.userId());
        if (visit.getStatus() == VisitStatus.COMPLETED) {
            return visitMapper.toResponse(visit);
        }
        if (visit.getStatus() == VisitStatus.CANCELLED) {
            throw new ConflictException("Une visite annulee ne peut pas etre terminee");
        }
        if (!visit.getContact().isActive()) {
            throw new ConflictException("La visite d'un contact desactive ne peut pas etre terminee");
        }
        if (visit.getScheduledStart().isAfter(LocalDateTime.now(clock))) {
            throw new ConflictException("Une visite ne peut etre marquee effectuee qu'apres son debut");
        }
        Instant now = Instant.now(clock);
        visit.setStatus(VisitStatus.COMPLETED);
        visit.setUpdatedAt(now);
        Visit saved = visitRepository.saveAndFlush(visit);

        Interaction derived = new Interaction(visit.getOwnerId(), visit.getContact(), saved,
                InteractionType.IN_PERSON, visit.getScheduledStart(), derivedDurationMinutes(visit),
                null, DataSource.DERIVED, now);
        try {
            interactionRepository.saveAndFlush(derived);
        } catch (DataIntegrityViolationException e) {
            // Deux requetes simultanees : l'unicite de visit_id garantit une seule interaction.
            throw new ConflictException("Cette visite vient d'etre marquee comme effectuee");
        }
        return visitMapper.toResponse(saved);
    }

    // ---------------------------------------------------------------- utilitaires

    /** Duree reelle seulement si une fin est prevue et fait au moins une minute (contrainte duree > 0). */
    private static Integer derivedDurationMinutes(Visit visit) {
        if (visit.getScheduledEnd() == null) {
            return null;
        }
        long minutes = Duration.between(visit.getScheduledStart(), visit.getScheduledEnd()).toMinutes();
        return minutes > 0 ? (int) Math.min(minutes, Integer.MAX_VALUE) : null;
    }

    private Contact findOwnedContact(Long contactId, String ownerId) {
        return contactRepository.findByIdAndOwnerId(contactId, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Contact introuvable"));
    }

    /** Inexistante ou appartenant a un autre retraite : meme reponse 404. */
    private Visit findOwnedVisit(Long id, String ownerId) {
        return visitRepository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Visite introuvable"));
    }
}