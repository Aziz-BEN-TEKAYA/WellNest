package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.config.security.SecurityRole;
import tn.esprit.ms5.dto.review.ReviewRequest;
import tn.esprit.ms5.dto.review.ReviewResponse;
import tn.esprit.ms5.entity.Activity;
import tn.esprit.ms5.entity.Participation;
import tn.esprit.ms5.entity.Review;
import tn.esprit.ms5.entity.enums.ActivityStatus;
import tn.esprit.ms5.entity.enums.ActivityVisibility;
import tn.esprit.ms5.entity.enums.ParticipationStatus;
import tn.esprit.ms5.exception.ConflictException;
import tn.esprit.ms5.exception.ResourceNotFoundException;
import tn.esprit.ms5.mapper.ReviewMapper;
import tn.esprit.ms5.repository.ActivityRepository;
import tn.esprit.ms5.repository.ParticipationRepository;
import tn.esprit.ms5.repository.ReviewRepository;

/**
 * Avis (T4). Le droit d'ecrire depend de la PARTICIPATION, pas du role : participation ACCEPTED avec compte,
 * activite non annulee, date de fin passee, pas l'organisateur, un seul avis par participation.
 * Le statut COMPLETED n'intervient pas (il depend de la cloture automatique, hors T4).
 * Seul l'auteur modifie ou supprime son avis ; la suppression est physique.
 */
@Service
public class ReviewService {

    private static final int MAX_NAME_LENGTH = 200;

    private final ReviewRepository reviewRepository;
    private final ParticipationRepository participationRepository;
    private final ActivityRepository activityRepository;
    private final ReviewMapper mapper;
    private final ActivityAccessGuard accessGuard;
    private final Clock clock;

    public ReviewService(ReviewRepository reviewRepository,
                         ParticipationRepository participationRepository,
                         ActivityRepository activityRepository,
                         ReviewMapper mapper,
                         ActivityAccessGuard accessGuard,
                         Clock clock) {
        this.reviewRepository = reviewRepository;
        this.participationRepository = participationRepository;
        this.activityRepository = activityRepository;
        this.mapper = mapper;
        this.accessGuard = accessGuard;
        this.clock = clock;
    }

    @Transactional
    public ReviewResponse createReview(Long activityId, ReviewRequest request) {
        CurrentUser user = accessGuard.requireCatalogReader();
        if (user.role() == SecurityRole.SPECIALIST) {
            throw new AccessDeniedException("Seuls les retraites et les aidants peuvent laisser un avis");
        }
        Activity activity = activityRepository.findById(activityId)
                .orElseThrow(() -> new ResourceNotFoundException("Activite introuvable"));
        if (activity.getOrganizerId().equals(user.userId())) {
            throw new AccessDeniedException("L'organisateur ne peut pas noter sa propre activite");
        }
        Participation participation = participationRepository
                .findByActivityAndParticipant(activityId, user.userId()).orElse(null);
        if (participation == null && activity.getVisibility() == ActivityVisibility.INVITATION_ONLY) {
            throw new ResourceNotFoundException("Activite introuvable"); // existence cachee
        }
        if (participation == null || participation.getStatus() != ParticipationStatus.ACCEPTED) {
            throw new AccessDeniedException("Seuls les participants dont la participation est acceptee peuvent laisser un avis");
        }
        if (activity.getStatus() == ActivityStatus.CANCELLED) {
            throw new ConflictException("Une activite annulee ne peut pas etre notee");
        }
        if (activity.getEndDateTime().isAfter(LocalDateTime.now(clock))) {
            throw new ConflictException("Un avis n'est possible qu'apres la fin de l'activite");
        }
        if (reviewRepository.existsByParticipationId(participation.getId())) {
            throw new ConflictException("Vous avez deja laisse un avis pour cette activite");
        }
        String name = StringUtils.hasText(user.displayName()) ? user.displayName() : participation.getParticipantName();
        Review review = new Review(participation, toAuthorName(name), request.rating());
        review.setComment(trimToNull(request.comment()));
        Instant now = Instant.now(clock);
        review.setCreatedAt(now);
        review.setUpdatedAt(now);
        try {
            return mapper.toResponse(reviewRepository.saveAndFlush(review), user.userId());
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("Vous avez deja laisse un avis pour cette activite");
        }
    }

    /** Avis d'une activite. INVITATION_ONLY : seulement l'organisateur et ses participants acceptes (404 sinon). */
    @Transactional(readOnly = true)
    public List<ReviewResponse> listForActivity(Long activityId) {
        CurrentUser user = accessGuard.requireCatalogReader();
        Activity activity = activityRepository.findById(activityId)
                .orElseThrow(() -> new ResourceNotFoundException("Activite introuvable"));
        if (activity.getVisibility() == ActivityVisibility.INVITATION_ONLY
                && !activity.getOrganizerId().equals(user.userId())
                && !participationRepository.existsByActivityIdAndParticipantUserIdAndStatus(
                activityId, user.userId(), ParticipationStatus.ACCEPTED)) {
            throw new ResourceNotFoundException("Activite introuvable");
        }
        return reviewRepository.findAllByActivity(activityId).stream()
                .map(r -> mapper.toResponse(r, user.userId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> listMine() {
        CurrentUser user = accessGuard.requireCatalogReader();
        return reviewRepository.findAllByAuthor(user.userId()).stream()
                .map(r -> mapper.toResponse(r, user.userId()))
                .toList();
    }

    @Transactional
    public ReviewResponse updateReview(Long id, ReviewRequest request) {
        CurrentUser user = accessGuard.requireCatalogReader();
        Review review = findAuthoredReview(id, user, "Seul l'auteur peut modifier son avis");
        review.setRating(request.rating());
        review.setComment(trimToNull(request.comment()));
        review.setUpdatedAt(Instant.now(clock));
        return mapper.toResponse(reviewRepository.saveAndFlush(review), user.userId());
    }

    /** Suppression physique par l'auteur ; il peut ensuite ecrire un nouvel avis. */
    @Transactional
    public void deleteReview(Long id) {
        CurrentUser user = accessGuard.requireCatalogReader();
        Review review = findAuthoredReview(id, user, "Seul l'auteur peut supprimer son avis");
        reviewRepository.delete(review);
    }

    // ---------------------------------------------------------------- utilitaires

    /** Auteur : accepte. Autre : 404 si l'activite est INVITATION_ONLY et que l'on n'en est pas l'organisateur, sinon 403. */
    private Review findAuthoredReview(Long id, CurrentUser user, String deniedMessage) {
        Review review = reviewRepository.findWithParticipationById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Avis introuvable"));
        Participation participation = review.getParticipation();
        if (user.userId().equals(participation.getParticipantUserId())) {
            return review;
        }
        Activity activity = participation.getActivity();
        if (activity.getVisibility() == ActivityVisibility.INVITATION_ONLY
                && !activity.getOrganizerId().equals(user.userId())) {
            throw new ResourceNotFoundException("Avis introuvable");
        }
        throw new AccessDeniedException(deniedMessage);
    }

    /** "Leila Ben Ali" -> "Leila A." ; un seul mot (ou un identifiant) est conserve tel quel. */
    static String toAuthorName(String fullName) {
        String[] parts = fullName.trim().split("\\s+");
        String result;
        if (parts.length < 2) {
            result = parts[0];
        } else {
            result = parts[0] + " " + parts[parts.length - 1].substring(0, 1).toUpperCase(Locale.ROOT) + ".";
        }
        return result.length() > MAX_NAME_LENGTH ? result.substring(0, MAX_NAME_LENGTH) : result;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}