package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.dto.contact.ContactCreateRequest;
import tn.esprit.ms5.dto.contact.ContactResponse;
import tn.esprit.ms5.dto.contact.ContactUpdateRequest;
import tn.esprit.ms5.entity.ConsentHistory;
import tn.esprit.ms5.entity.Participation;
import tn.esprit.ms5.entity.enums.ParticipationStatus;
import tn.esprit.ms5.repository.ParticipationRepository;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.SharingPermission;
import tn.esprit.ms5.entity.Visit;
import tn.esprit.ms5.entity.enums.VisitStatus;
import tn.esprit.ms5.exception.ConflictException;
import tn.esprit.ms5.exception.ResourceNotFoundException;
import tn.esprit.ms5.mapper.ContactMapper;
import tn.esprit.ms5.repository.ContactRepository;
import tn.esprit.ms5.repository.SharingPermissionRepository;
import tn.esprit.ms5.repository.VisitRepository;

/**
 * Gestion des contacts d'un retraite. Aucune suppression physique, aucune reactivation.
 * L'identite du proprietaire vient uniquement de l'utilisateur courant (jamais du client).
 */
@Service
public class ContactService {

    /** Nom de l'index unique partiel PostgreSQL (db/postgresql/constraints.sql). */
    private static final String EMAIL_INDEX = "uq_contact_owner_active_email";
    private static final int OWNER_NAME_MAX_LENGTH = 200;

    private final ContactRepository contactRepository;
    private final SharingPermissionRepository permissionRepository;
    private final VisitRepository visitRepository;
    private final ParticipationRepository participationRepository;
    private final ConsentRecorder consentRecorder;
    private final ContactMapper contactMapper;
    private final RetireeGuard retireeGuard;
    private final Clock clock;

    public ContactService(ContactRepository contactRepository,
                          SharingPermissionRepository permissionRepository,
                          VisitRepository visitRepository,
                          ParticipationRepository participationRepository,
                          ConsentRecorder consentRecorder,
                          ContactMapper contactMapper,
                          RetireeGuard retireeGuard,
                          Clock clock) {
        this.contactRepository = contactRepository;
        this.permissionRepository = permissionRepository;
        this.visitRepository = visitRepository;
        this.participationRepository = participationRepository;
        this.consentRecorder = consentRecorder;
        this.contactMapper = contactMapper;
        this.retireeGuard = retireeGuard;
        this.clock = clock;
    }

    @Transactional
    public ContactResponse create(ContactCreateRequest request) {
        CurrentUser owner = retireeGuard.requireRetiree();
        Contact contact = contactMapper.toEntity(request, owner.userId(), ownerNameOf(owner));
        ensureEmailAvailable(owner.userId(), contact.getEmail(), null);
        Instant now = Instant.now(clock);
        contact.setCreatedAt(now);
        contact.setUpdatedAt(now);
        return contactMapper.toResponse(saveOrConflict(contact));
    }

    /** Contacts du retraite connecte, tries par nom puis prenom. Actifs seulement par defaut. */
    @Transactional(readOnly = true)
    public List<ContactResponse> list(boolean includeInactive) {
        CurrentUser owner = retireeGuard.requireRetiree();
        List<Contact> found = includeInactive
                ? contactRepository.findByOwnerId(owner.userId())
                : contactRepository.findByOwnerIdAndActiveTrue(owner.userId());
        return found.stream()
                .sorted(Comparator.comparing(Contact::getLastName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Contact::getFirstName, String.CASE_INSENSITIVE_ORDER))
                .map(contactMapper::toResponse)
                .toList();
    }

    /** Un contact desactive reste consultable (historique). */
    @Transactional(readOnly = true)
    public ContactResponse get(Long id) {
        CurrentUser owner = retireeGuard.requireRetiree();
        return contactMapper.toResponse(findOwnedContact(id, owner.userId()));
    }

    @Transactional
    public ContactResponse update(Long id, ContactUpdateRequest request) {
        CurrentUser owner = retireeGuard.requireRetiree();
        Contact contact = findOwnedContact(id, owner.userId());
        if (!contact.isActive()) {
            throw new ConflictException("Un contact desactive ne peut pas etre modifie");
        }
        contactMapper.updateEntity(request, contact);
        ensureEmailAvailable(owner.userId(), contact.getEmail(), contact.getId());
        contact.setUpdatedAt(Instant.now(clock));
        return contactMapper.toResponse(saveOrConflict(contact));
    }

    /**
     * Desactivation logique, en une seule transaction :
     *  1. revoque les permissions accordees (historique performedBy = SYSTEM) ;
     *  2. annule les visites FUTURES encore PLANNED (les visites terminees, annulees ou deja
     *     commencees restent inchangees ; les interactions sont conservees) ;
     *  3. passe active a false.
     * Deja desactive : aucune operation, aucune erreur.
     */
    @Transactional
    public ContactResponse deactivate(Long id) {
        CurrentUser owner = retireeGuard.requireRetiree();
        Contact contact = findOwnedContact(id, owner.userId());
        if (!contact.isActive()) {
            return contactMapper.toResponse(contact);
        }
        Instant now = Instant.now(clock);
        for (SharingPermission permission : permissionRepository.findByContactIdAndGrantedTrue(contact.getId())) {
            consentRecorder.revoke(permission, ConsentHistory.SYSTEM, now);
        }
        cancelFuturePlannedVisits(contact, now);
        cancelPendingInvitations(contact, now);
        contact.setActive(false);
        contact.setUpdatedAt(now);
        return contactMapper.toResponse(contactRepository.saveAndFlush(contact));
    }

    // ---------------------------------------------------------------- utilitaires

    private void cancelFuturePlannedVisits(Contact contact, Instant now) {
        List<Visit> futureVisits = visitRepository.findByContactIdAndStatusAndScheduledStartAfter(
                contact.getId(), VisitStatus.PLANNED, LocalDateTime.now(clock));
        for (Visit visit : futureVisits) {
            visit.setStatus(VisitStatus.CANCELLED);
            visit.setUpdatedAt(now);
        }
        visitRepository.saveAll(futureVisits);
    }

    /** Inexistant ou appartenant a un autre retraite : meme reponse 404. */
    /**
     * Annule les invitations en attente liees a ce contact, pour les activites a venir :
     * celles que le senior lui a envoyees, et celles que cet aidant a envoyees au senior.
     */
    private void cancelPendingInvitations(Contact contact, Instant now) {
        LocalDateTime localNow = LocalDateTime.now(clock);
        List<Participation> pending = new ArrayList<>(
                participationRepository.findPendingInvitationsOfContact(contact.getId(), localNow));
        if (contact.isCaregiver() && contact.getLinkedUserId() != null
                && !hasOtherCaregiverContact(contact)) {
            pending.addAll(participationRepository.findPendingInvitationsFromCaregiver(
                    contact.getLinkedUserId(), contact.getOwnerId(), localNow));
        }
        for (Participation participation : pending) {
            participation.setStatus(ParticipationStatus.CANCELLED);
            participation.setRespondedAt(now);
        }
        participationRepository.saveAll(pending);
    }

    private boolean hasOtherCaregiverContact(Contact contact) {
        return contactRepository.findByOwnerIdAndActiveTrue(contact.getOwnerId()).stream()
                .anyMatch(other -> !other.getId().equals(contact.getId()) && other.isCaregiver()
                        && contact.getLinkedUserId().equals(other.getLinkedUserId()));
    }

    private Contact findOwnedContact(Long id, String ownerId) {
        return contactRepository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Contact introuvable"));
    }

    /** E-mail unique parmi les contacts ACTIFS du meme retraite, casse ignoree. */
    private void ensureEmailAvailable(String ownerId, String email, Long excludedContactId) {
        if (email == null) {
            return;
        }
        boolean taken = excludedContactId == null
                ? contactRepository.existsByOwnerIdAndActiveTrueAndEmailIgnoreCase(ownerId, email)
                : contactRepository.existsByOwnerIdAndActiveTrueAndEmailIgnoreCaseAndIdNot(
                ownerId, email, excludedContactId);
        if (taken) {
            throw new ConflictException("Un contact actif utilise deja cette adresse e-mail");
        }
    }

    /** Filet de securite : deux requetes simultanees peuvent passer le controle ci-dessus. */
    private Contact saveOrConflict(Contact contact) {
        try {
            return contactRepository.saveAndFlush(contact);
        } catch (DataIntegrityViolationException e) {
            if (isEmailUniquenessViolation(e)) {
                throw new ConflictException("Un contact actif utilise deja cette adresse e-mail");
            }
            throw e;
        }
    }

    private static boolean isEmailUniquenessViolation(Throwable error) {
        Throwable current = error;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && message.contains(EMAIL_INDEX)) {
                return true;
            }
            current = current.getCause() == current ? null : current.getCause();
        }
        return false;
    }

    /** owner_name est NOT NULL (200 max) : repli sur l'identifiant si le nom est vide. */
    private static String ownerNameOf(CurrentUser owner) {
        String name = StringUtils.hasText(owner.displayName()) ? owner.displayName().trim() : owner.userId();
        return name.length() > OWNER_NAME_MAX_LENGTH ? name.substring(0, OWNER_NAME_MAX_LENGTH) : name;
    }
}