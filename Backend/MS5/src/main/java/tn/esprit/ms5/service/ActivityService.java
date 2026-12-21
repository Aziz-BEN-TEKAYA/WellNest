package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.config.security.SecurityRole;
import tn.esprit.ms5.dto.activity.ActivityCounts;
import tn.esprit.ms5.dto.activity.ActivityCreateRequest;
import tn.esprit.ms5.dto.activity.ActivityResponse;
import tn.esprit.ms5.dto.activity.ActivityUpdateRequest;
import tn.esprit.ms5.entity.Activity;
import tn.esprit.ms5.entity.enums.ActivityCategory;
import tn.esprit.ms5.entity.enums.ActivityStatus;
import tn.esprit.ms5.entity.enums.ActivityType;
import tn.esprit.ms5.entity.enums.ActivityVisibility;
import tn.esprit.ms5.entity.enums.UserRole;
import tn.esprit.ms5.exception.BadRequestException;
import tn.esprit.ms5.exception.ConflictException;
import tn.esprit.ms5.exception.ResourceNotFoundException;
import tn.esprit.ms5.mapper.ActivityMapper;
import tn.esprit.ms5.repository.ActivityRepository;
import tn.esprit.ms5.repository.ActivitySpecifications;

/**
 * Activites sociales (T3). Aucune suppression physique.
 * Regles : l'organisateur vient de l'utilisateur authentifie ; une activite INVITATION_ONLY n'existe
 * que pour son organisateur (404 pour les autres) ; la modification utilise le verrouillage optimiste.
 * Les compteurs (participations, demandes, avis) sont calcules par ActivityCountService (T4).
 */
@Service
public class ActivityService {

    private static final int MAX_NAME_LENGTH = 200;

    private final ActivityRepository activityRepository;
    private final ActivityMapper activityMapper;
    private final ActivityAccessGuard accessGuard;
    private final ActivityCountService countService;
    private final Clock clock;

    public ActivityService(ActivityRepository activityRepository,
                           ActivityMapper activityMapper,
                           ActivityAccessGuard accessGuard,
                           ActivityCountService countService,
                           Clock clock) {
        this.activityRepository = activityRepository;
        this.activityMapper = activityMapper;
        this.accessGuard = accessGuard;
        this.countService = countService;
        this.clock = clock;
    }

    @Transactional
    public ActivityResponse createActivity(ActivityCreateRequest request) {
        CurrentUser user = accessGuard.requireOrganizer();
        UserRole role = ActivityAccessGuard.toUserRole(user.role());
        if (role == UserRole.SPECIALIST && request.visibility() == ActivityVisibility.INVITATION_ONLY) {
            throw new AccessDeniedException("Un specialiste ne peut creer que des activites du catalogue");
        }
        if (!request.startDateTime().isAfter(LocalDateTime.now(clock))) {
            throw new BadRequestException("Une activite doit commencer dans le futur");
        }
        Activity activity = activityMapper.toEntity(request, user.userId(), organizerName(user), role);
        Instant now = Instant.now(clock);
        activity.setCreatedAt(now);
        activity.setUpdatedAt(now);
        return activityMapper.toResponse(activityRepository.saveAndFlush(activity)); // nouvelle : compteurs a 0
    }

    /** Catalogue a venir : debut le plus proche d'abord. Periode [from, to[ sur la date de debut. */
    @Transactional(readOnly = true)
    public List<ActivityResponse> getUpcomingActivities(ActivityCategory category, ActivityType type,
                                                        String city, LocalDateTime from, LocalDateTime to) {
        accessGuard.requireCatalogReader();
        DateRange range = DateRange.of(from, to);
        Specification<Activity> spec = ActivitySpecifications.upcoming(
                LocalDateTime.now(clock), category, type, city, range.from(), range.to());
        Sort sort = Sort.by(Sort.Order.asc("startDateTime"), Sort.Order.asc("id"));
        return respondAll(activityRepository.findAll(spec, sort));
    }

    /** Catalogue passe : fin la plus recente d'abord. Periode [from, to[ sur la date de fin. */
    @Transactional(readOnly = true)
    public List<ActivityResponse> getPastActivities(ActivityCategory category, ActivityType type,
                                                    String city, LocalDateTime from, LocalDateTime to) {
        accessGuard.requireCatalogReader();
        DateRange range = DateRange.of(from, to);
        Specification<Activity> spec = ActivitySpecifications.past(
                LocalDateTime.now(clock), category, type, city, range.from(), range.to());
        Sort sort = Sort.by(Sort.Order.desc("endDateTime"), Sort.Order.desc("id"));
        return respondAll(activityRepository.findAll(spec, sort));
    }

    /** Activites organisees par l'utilisateur courant, y compris INVITATION_ONLY et annulees. */
    @Transactional(readOnly = true)
    public List<ActivityResponse> getMyActivities() {
        CurrentUser user = accessGuard.requireCatalogReader();
        return respondAll(activityRepository.findByOrganizerIdOrderByStartDateTimeDescIdDesc(user.userId()));
    }

    @Transactional(readOnly = true)
    public ActivityResponse getActivityById(Long id) {
        CurrentUser user = accessGuard.requireCatalogReader();
        Activity activity = findActivity(id);
        if (activity.getVisibility() == ActivityVisibility.INVITATION_ONLY && !isOrganizer(activity, user)) {
            throw notFound(); // 404 et non 403 : on ne revele pas l'existence
        }
        return respond(activity);
    }

    @Transactional
    public ActivityResponse updateActivity(Long id, ActivityUpdateRequest request) {
        CurrentUser user = accessGuard.requireOrganizer();
        Activity activity = findForModification(id, user, false,
                "Seul l'organisateur peut modifier cette activite");
        LocalDateTime now = LocalDateTime.now(clock);

        if (!request.version().equals(activity.getVersion())) {
            throw new ConflictException("L'activite a ete modifiee entre-temps. Rechargez-la puis recommencez");
        }
        if (activity.getStatus() != ActivityStatus.SCHEDULED) {
            throw new ConflictException("Seule une activite planifiee peut etre modifiee");
        }
        if (!activity.getEndDateTime().isAfter(now)) {
            throw new ConflictException("Une activite terminee ne peut plus etre modifiee");
        }
        boolean startChanged = !request.startDateTime().equals(activity.getStartDateTime());
        if (startChanged && !request.startDateTime().isAfter(now)) {
            throw new BadRequestException("La nouvelle date de debut doit etre dans le futur");
        }
        // T4 : la capacite ne peut pas descendre sous le nombre de participants deja acceptes
        int accepted = countService.countsFor(List.of(id)).getOrDefault(id, ActivityCounts.ZERO)
                .acceptedParticipationCount();
        if (request.maxCapacity() < accepted) {
            throw new ConflictException("La capacite ne peut pas etre inferieure au nombre de participants acceptes ("
                    + accepted + ")");
        }
        activityMapper.updateEntity(request, activity);
        activity.setUpdatedAt(Instant.now(clock));
        // saveAndFlush : un conflit de version (requetes simultanees) est detecte tout de suite -> 409
        return respond(activityRepository.saveAndFlush(activity));
    }

    /**
     * Annule une activite avant sa fin. Deja annulee : 200 sans changement. Terminee (COMPLETED ou date
     * de fin passee) : 409. L'ADMIN peut annuler meme une activite INVITATION_ONLY.
     */
    @Transactional
    public ActivityResponse cancelActivity(Long id) {
        CurrentUser user = accessGuard.requireOrganizerOrAdmin();
        Activity activity = findForModification(id, user, true,
                "Seul l'organisateur ou un administrateur peut annuler cette activite");

        if (activity.getStatus() == ActivityStatus.CANCELLED) {
            return respond(activity);
        }
        if (activity.getStatus() == ActivityStatus.COMPLETED
                || !activity.getEndDateTime().isAfter(LocalDateTime.now(clock))) {
            throw new ConflictException("Une activite terminee ne peut pas etre annulee");
        }
        activity.setStatus(ActivityStatus.CANCELLED);
        activity.setUpdatedAt(Instant.now(clock));
        return respond(activityRepository.saveAndFlush(activity));
    }

    // ---------------------------------------------------------------- utilitaires

    private ActivityResponse respond(Activity activity) {
        ActivityCounts counts = countService.countsFor(List.of(activity.getId()))
                .getOrDefault(activity.getId(), ActivityCounts.ZERO);
        return activityMapper.toResponse(activity, counts);
    }

    /** Une seule paire de requetes de comptage pour toute la liste. */
    private List<ActivityResponse> respondAll(List<Activity> activities) {
        Map<Long, ActivityCounts> counts = countService.countsFor(activities.stream().map(Activity::getId).toList());
        return activities.stream()
                .map(a -> activityMapper.toResponse(a, counts.getOrDefault(a.getId(), ActivityCounts.ZERO)))
                .toList();
    }

    private Activity findActivity(Long id) {
        return activityRepository.findById(id).orElseThrow(ActivityService::notFound);
    }

    /**
     * Charge l'activite pour la modifier. Organisateur : accepte. ADMIN : accepte si adminAllowed.
     * Autre utilisateur : 404 si INVITATION_ONLY (existence cachee), sinon 403.
     */
    private Activity findForModification(Long id, CurrentUser user, boolean adminAllowed, String deniedMessage) {
        Activity activity = findActivity(id);
        if (isOrganizer(activity, user) || (adminAllowed && user.role() == SecurityRole.ADMIN)) {
            return activity;
        }
        if (activity.getVisibility() == ActivityVisibility.INVITATION_ONLY) {
            throw notFound();
        }
        throw new AccessDeniedException(deniedMessage);
    }

    private static boolean isOrganizer(Activity activity, CurrentUser user) {
        return activity.getOrganizerId().equals(user.userId());
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Activite introuvable");
    }

    /** Nom copie en base (colonne limitee a 200) ; repli sur l'identifiant si le token n'a pas de nom. */
    private static String organizerName(CurrentUser user) {
        String name = StringUtils.hasText(user.displayName()) ? user.displayName().trim() : user.userId();
        return name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH) : name;
    }
}