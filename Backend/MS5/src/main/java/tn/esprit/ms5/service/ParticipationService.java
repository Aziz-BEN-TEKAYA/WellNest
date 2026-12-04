package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.config.security.SecurityRole;
import tn.esprit.ms5.dto.participation.InvitationCreateRequest;
import tn.esprit.ms5.dto.participation.ParticipationCreateRequest;
import tn.esprit.ms5.dto.participation.ParticipationResponse;
import tn.esprit.ms5.entity.Activity;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.Participation;
import tn.esprit.ms5.entity.enums.ActivityStatus;
import tn.esprit.ms5.entity.enums.ActivityVisibility;
import tn.esprit.ms5.entity.enums.ParticipationOrigin;
import tn.esprit.ms5.entity.enums.ParticipationStatus;
import tn.esprit.ms5.entity.enums.UserRole;
import tn.esprit.ms5.exception.BadRequestException;
import tn.esprit.ms5.exception.ConflictException;
import tn.esprit.ms5.exception.ResourceNotFoundException;
import tn.esprit.ms5.mapper.ParticipationMapper;
import tn.esprit.ms5.repository.ActivityRepository;
import tn.esprit.ms5.repository.ContactRepository;
import tn.esprit.ms5.repository.ParticipationRepository;

/**
 * Demandes de participation, invitations et reponses (T4).
 *
 * Qui repond : une DEMANDE (REQUEST) -> l'organisateur ; une INVITATION avec compte (cas B, D) -> l'invite ;
 * une INVITATION sans compte (cas C) -> l'organisateur, qui enregistre la reponse.
 * Capacite : seule l'ACCEPTATION occupe une place. Elle verrouille la ligne de l'activite (FOR UPDATE) puis
 * compte les acceptes : deux acceptations simultanees sont serialisees, la capacite ne peut pas etre depassee.
 * Une reponse n'est possible qu'avant le debut de l'activite.
 */
@Service
public class ParticipationService {

    private static final int MAX_NAME_LENGTH = 200;
    private static final String DUPLICATE_MESSAGE =
            "Une participation (demande ou invitation) existe deja pour cette personne sur cette activite";

    private final ParticipationRepository participationRepository;
    private final ActivityRepository activityRepository;
    private final ContactRepository contactRepository;
    private final ParticipationMapper mapper;
    private final ActivityAccessGuard accessGuard;
    private final Clock clock;

    public ParticipationService(ParticipationRepository participationRepository,
                                ActivityRepository activityRepository,
                                ContactRepository contactRepository,
                                ParticipationMapper mapper,
                                ActivityAccessGuard accessGuard,
                                Clock clock) {
        this.participationRepository = participationRepository;
        this.activityRepository = activityRepository;
        this.contactRepository = contactRepository;
        this.mapper = mapper;
        this.accessGuard = accessGuard;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- creation

    /** Cas A : un retraite demande a rejoindre une activite du catalogue. La demande est PENDING. */
    @Transactional
    public ParticipationResponse requestParticipation(Long activityId, ParticipationCreateRequest request) {
        CurrentUser user = accessGuard.requireCatalogReader();
        if (user.role() != SecurityRole.RETIREE) {
            throw new AccessDeniedException("Seul un retraite peut demander a participer a une activite");
        }
        Activity activity = findActivity(activityId);
        if (isOrganizer(activity, user.userId())) {
            throw new ConflictException("L'organisateur ne peut pas participer a sa propre activite");
        }
        if (activity.getVisibility() == ActivityVisibility.INVITATION_ONLY) {
            throw activityNotFound(); // pas dans le catalogue : existence cachee
        }
        requireOpenForJoining(activity);
        if (participationRepository.existsByActivityIdAndParticipantUserId(activityId, user.userId())) {
            throw new ConflictException(DUPLICATE_MESSAGE);
        }
        String message = request == null ? null : trimToNull(request.message());
        Participation participation = new Participation(activity, null, user.userId(), userName(user),
                UserRole.RETIREE, ParticipationOrigin.REQUEST, message, Instant.now(clock));
        return save(participation);
    }

    /** Invitation par l'organisateur : contact du carnet (retraite : cas B/C) ou retraite suivi (aidant : cas D). */
    @Transactional
    public ParticipationResponse invite(Long activityId, InvitationCreateRequest request) {
        CurrentUser user = accessGuard.requireOrganizer();
        Activity activity = findForOrganizer(activityId, user);
        requireOpenForJoining(activity);
        String message = trimToNull(request.message());
        if (request.contactId() != null) {
            return inviteContact(activity, user, request.contactId(), message);
        }
        if (!StringUtils.hasText(request.inviteeUserId())) {
            throw new BadRequestException("Indiquez un contact ou l'identifiant d'un retraite");
        }
        return inviteRetiree(activity, user, request.inviteeUserId().trim(), message);
    }

    private ParticipationResponse inviteContact(Activity activity, CurrentUser user, Long contactId, String message) {
        if (user.role() != SecurityRole.RETIREE) {
            throw new AccessDeniedException("Seul un retraite peut inviter un proche de son carnet de contacts");
        }
        Contact contact = contactRepository.findByIdAndOwnerId(contactId, user.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Contact introuvable"));
        if (!contact.isActive()) {
            throw new ConflictException("Ce contact est desactive : impossible de l'inviter");
        }
        String linkedUserId = contact.getLinkedUserId();
        if (user.userId().equals(linkedUserId)) {
            throw new ConflictException("Vous ne pouvez pas vous inviter vous-meme");
        }
        boolean duplicate = participationRepository.existsByActivityIdAndContactId(activity.getId(), contact.getId())
                || (linkedUserId != null
                && participationRepository.existsByActivityIdAndParticipantUserId(activity.getId(), linkedUserId));
        if (duplicate) {
            throw new ConflictException(DUPLICATE_MESSAGE);
        }
        // Cas B (compte) : role deduit du contact (aidant ou non). Cas C (sans compte) : ni compte, ni role.
        UserRole role = linkedUserId == null ? null : (contact.isCaregiver() ? UserRole.CAREGIVER : UserRole.RETIREE);
        Participation participation = new Participation(activity, contact, linkedUserId, contactName(contact), role,
                ParticipationOrigin.INVITATION, message, Instant.now(clock));
        return save(participation);
    }

    private ParticipationResponse inviteRetiree(Activity activity, CurrentUser user, String retireeId, String message) {
        if (user.role() != SecurityRole.CAREGIVER) {
            throw new AccessDeniedException(
                    "Seul un aidant peut inviter un retraite qui l'a enregistre comme aidant");
        }
        if (retireeId.equals(user.userId())) {
            throw new BadRequestException("Vous ne pouvez pas vous inviter vous-meme");
        }
        // Le retraite doit avoir enregistre cet aidant (contact actif, aidant, lie a son compte) : sinon 404.
        Contact link = contactRepository.findByOwnerIdAndActiveTrue(retireeId).stream()
                .filter(c -> c.isCaregiver() && user.userId().equals(c.getLinkedUserId()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucun retraite correspondant ne vous a enregistre comme aidant"));
        if (participationRepository.existsByActivityIdAndParticipantUserId(activity.getId(), retireeId)) {
            throw new ConflictException(DUPLICATE_MESSAGE);
        }
        Participation participation = new Participation(activity, null, retireeId, truncate(link.getOwnerName()),
                UserRole.RETIREE, ParticipationOrigin.INVITATION, message, Instant.now(clock));
        return save(participation);
    }

    // ---------------------------------------------------------------- consultation

    /** Toutes les participations d'une activite : organisateur uniquement. Filtres facultatifs. */
    @Transactional(readOnly = true)
    public List<ParticipationResponse> listForActivity(Long activityId, ParticipationStatus status,
                                                       ParticipationOrigin origin) {
        CurrentUser user = accessGuard.requireCatalogReader();
        findForOrganizer(activityId, user);
        return participationRepository.findAllByActivity(activityId).stream()
                .filter(p -> matches(p, status, origin))
                .map(mapper::toResponse)
                .toList();
    }

    /** Ma participation (demande ou invitation) a une activite : 404 si je n'en ai pas. */
    @Transactional(readOnly = true)
    public ParticipationResponse getMyParticipationForActivity(Long activityId) {
        CurrentUser user = accessGuard.requireCatalogReader();
        return participationRepository.findByActivityAndParticipant(activityId, user.userId())
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Aucune participation de votre part pour cette activite"));
    }

    /** Mon historique : demandes et invitations recues, la plus recente d'abord. */
    @Transactional(readOnly = true)
    public List<ParticipationResponse> listMine(ParticipationStatus status, ParticipationOrigin origin) {
        CurrentUser user = accessGuard.requireCatalogReader();
        return participationRepository.findAllByParticipant(user.userId()).stream()
                .filter(p -> matches(p, status, origin))
                .map(mapper::toResponse)
                .toList();
    }

    /** Visible uniquement du participant et de l'organisateur ; les autres recoivent 404. */
    @Transactional(readOnly = true)
    public ParticipationResponse getById(Long id) {
        CurrentUser user = accessGuard.requireCatalogReader();
        Participation participation = findWithActivity(id);
        if (!isOrganizer(participation.getActivity(), user.userId()) && !isParticipant(participation, user)) {
            throw participationNotFound();
        }
        return mapper.toResponse(participation);
    }

    // ---------------------------------------------------------------- reponses

    @Transactional
    public ParticipationResponse accept(Long id) {
        return answer(id, ParticipationStatus.ACCEPTED);
    }

    /** Refuse une demande (organisateur) ou decline une invitation (invite, ou organisateur pour un proche sans compte). */
    @Transactional
    public ParticipationResponse reject(Long id) {
        return answer(id, ParticipationStatus.REJECTED);
    }

    private ParticipationResponse answer(Long id, ParticipationStatus target) {
        CurrentUser user = accessGuard.requireCatalogReader();
        // 1) verrou de l'activite AVANT toute lecture : les acceptations simultanees passent l'une apres l'autre
        Long activityId = participationRepository.findActivityIdById(id)
                .orElseThrow(ParticipationService::participationNotFound);
        activityRepository.findByIdForUpdate(activityId).orElseThrow(ParticipationService::activityNotFound);
        // 2) etat frais, apres obtention du verrou
        Participation participation = findWithActivity(id);
        requireResponder(participation, user);
        if (participation.getStatus() != ParticipationStatus.PENDING) {
            throw new ConflictException("Cette demande ou invitation a deja ete traitee");
        }
        Activity activity = participation.getActivity();
        requireOpenForJoining(activity);
        if (target == ParticipationStatus.ACCEPTED) {
            long accepted = participationRepository.countByActivityIdAndStatus(activityId, ParticipationStatus.ACCEPTED);
            if (accepted >= activity.getMaxCapacity()) {
                throw new ConflictException("L'activite est complete");
            }
        }
        participation.setStatus(target);
        participation.setRespondedAt(Instant.now(clock));
        return mapper.toResponse(participationRepository.saveAndFlush(participation));
    }

    /**
     * Desistement du participant (PENDING ou ACCEPTED), ou retrait d'une INVITATION par l'organisateur.
     * Deja annulee : 200 sans changement. Refusee : 409. Impossible une fois l'activite commencee.
     */
    @Transactional
    public ParticipationResponse cancel(Long id) {
        CurrentUser user = accessGuard.requireCatalogReader();
        Participation participation = findWithActivity(id);
        Activity activity = participation.getActivity();
        boolean organizer = isOrganizer(activity, user.userId());
        boolean participant = isParticipant(participation, user);
        if (!organizer && !participant) {
            throw participationNotFound();
        }
        if (participation.getStatus() == ParticipationStatus.CANCELLED) {
            return mapper.toResponse(participation);
        }
        boolean organizerMayCancel = organizer && participation.getOrigin() == ParticipationOrigin.INVITATION;
        if (!participant && !organizerMayCancel) {
            throw new AccessDeniedException(
                    "Seul le participant peut annuler une demande ; refusez-la plutot (organisateur)");
        }
        if (participation.getStatus() == ParticipationStatus.REJECTED) {
            throw new ConflictException("Une participation refusee ne peut pas etre annulee");
        }
        if (!activity.getStartDateTime().isAfter(LocalDateTime.now(clock))) {
            throw new ConflictException("L'activite a deja commence : l'annulation n'est plus possible");
        }
        participation.setStatus(ParticipationStatus.CANCELLED);
        if (participation.getRespondedAt() == null) {
            participation.setRespondedAt(Instant.now(clock));
        }
        return mapper.toResponse(participationRepository.saveAndFlush(participation));
    }

    // ---------------------------------------------------------------- utilitaires

    /**
     * Seule la bonne personne repond : l'organisateur (demande, ou proche sans compte), sinon l'invite.
     * Une personne liee a la participation mais qui n'a pas la main recoit 403 ; un inconnu recoit 404.
     */
    private void requireResponder(Participation participation, CurrentUser user) {
        boolean organizer = isOrganizer(participation.getActivity(), user.userId());
        boolean participant = isParticipant(participation, user);
        boolean organizerAnswers = participation.getOrigin() == ParticipationOrigin.REQUEST
                || participation.getParticipantUserId() == null;
        if (organizerAnswers ? organizer : participant) {
            if (!organizerAnswers && user.role() == SecurityRole.SPECIALIST) {
                throw new AccessDeniedException("Un specialiste ne peut pas repondre a une invitation");
            }
            return;
        }
        if (organizer || participant) {
            throw new AccessDeniedException("Vous n'etes pas la personne qui doit repondre a cette demande ou invitation");
        }
        throw participationNotFound();
    }

    /** Seule une activite planifiee, pas encore commencee, accepte de nouvelles demandes, invitations et reponses. */
    private void requireOpenForJoining(Activity activity) {
        if (activity.getStatus() != ActivityStatus.SCHEDULED) {
            throw new ConflictException("Cette activite est annulee ou terminee : plus de participation possible");
        }
        if (!activity.getStartDateTime().isAfter(LocalDateTime.now(clock))) {
            throw new ConflictException("Cette activite a deja commence : plus de participation possible");
        }
    }

    /** Organisateur : accepte. Autre : 404 si INVITATION_ONLY (existence cachee), sinon 403. */
    private Activity findForOrganizer(Long activityId, CurrentUser user) {
        Activity activity = findActivity(activityId);
        if (isOrganizer(activity, user.userId())) {
            return activity;
        }
        if (activity.getVisibility() == ActivityVisibility.INVITATION_ONLY) {
            throw activityNotFound();
        }
        throw new AccessDeniedException("Seul l'organisateur peut gerer les participations de cette activite");
    }

    private ParticipationResponse save(Participation participation) {
        try {
            return mapper.toResponse(participationRepository.saveAndFlush(participation));
        } catch (DataIntegrityViolationException e) {
            // Deux requetes simultanees : l'unicite en base garantit un seul enregistrement.
            throw new ConflictException(DUPLICATE_MESSAGE);
        }
    }

    private Activity findActivity(Long id) {
        return activityRepository.findById(id).orElseThrow(ParticipationService::activityNotFound);
    }

    private Participation findWithActivity(Long id) {
        return participationRepository.findWithActivityById(id).orElseThrow(ParticipationService::participationNotFound);
    }

    private static boolean matches(Participation p, ParticipationStatus status, ParticipationOrigin origin) {
        return (status == null || p.getStatus() == status) && (origin == null || p.getOrigin() == origin);
    }

    private static boolean isOrganizer(Activity activity, String userId) {
        return activity.getOrganizerId().equals(userId);
    }

    private static boolean isParticipant(Participation participation, CurrentUser user) {
        return user.userId().equals(participation.getParticipantUserId());
    }

    private static ResourceNotFoundException activityNotFound() {
        return new ResourceNotFoundException("Activite introuvable");
    }

    private static ResourceNotFoundException participationNotFound() {
        return new ResourceNotFoundException("Participation introuvable");
    }

    private static String userName(CurrentUser user) {
        return truncate(StringUtils.hasText(user.displayName()) ? user.displayName().trim() : user.userId());
    }

    private static String contactName(Contact contact) {
        return truncate(contact.getFirstName() + " " + contact.getLastName());
    }

    private static String truncate(String value) {
        return value.length() > MAX_NAME_LENGTH ? value.substring(0, MAX_NAME_LENGTH) : value;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}