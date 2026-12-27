package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.ms5.dto.hub.ActivityHubResponse;
import tn.esprit.ms5.entity.Contact;
import tn.esprit.ms5.entity.PhysicalActivityReview;
import tn.esprit.ms5.entity.ProcessedEvent;
import tn.esprit.ms5.repository.ActivityRepository;
import tn.esprit.ms5.repository.CircleActivityStats;
import tn.esprit.ms5.repository.ContactRepository;
import tn.esprit.ms5.repository.PhysicalActivityReviewRepository;
import tn.esprit.ms5.repository.ProcessedEventRepository;

/** A6 : reception des avis de MS2 et construction du hub d'activites. */
@Service
public class ActivityHubService {

    private final PhysicalActivityReviewRepository reviewRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final ContactRepository contactRepository;
    private final ActivityRepository activityRepository;
    private final RetireeGuard retireeGuard;
    private final Clock clock;

    public ActivityHubService(PhysicalActivityReviewRepository reviewRepository,
                              ProcessedEventRepository processedEventRepository,
                              ContactRepository contactRepository,
                              ActivityRepository activityRepository,
                              RetireeGuard retireeGuard,
                              Clock clock) {
        this.reviewRepository = reviewRepository;
        this.processedEventRepository = processedEventRepository;
        this.contactRepository = contactRepository;
        this.activityRepository = activityRepository;
        this.retireeGuard = retireeGuard;
        this.clock = clock;
    }

    /** Retourne false si l'evenement avait deja ete traite. */
    @Transactional
    public boolean saveReview(String eventId, String topic, Instant occurredAt, String userId, Long sessionId,
                              Long activityTypeId, String activityType, String category, String intensity,
                              int rating, String comment, boolean recommended) {
        if (processedEventRepository.existsById(eventId)) {
            return false;
        }
        processedEventRepository.saveAndFlush(new ProcessedEvent(eventId, topic, Instant.now(clock)));

        PhysicalActivityReview review = reviewRepository.findBySessionId(sessionId)
                .orElseGet(() -> new PhysicalActivityReview(sessionId));
        Instant reviewedAt = occurredAt == null ? Instant.now(clock) : occurredAt;
        // un ancien message arrive en retard ne doit pas ecraser un avis plus recent
        if (review.getReviewedAt() == null || !reviewedAt.isBefore(review.getReviewedAt())) {
            review.apply(userId, activityTypeId, activityType, category, intensity, rating, comment,
                    recommended, reviewedAt, eventId);
            reviewRepository.save(review);
        }
        return true;
    }

    /** Le senior est toujours celui du token : jamais un userId envoye par le navigateur. */
    @Transactional(readOnly = true)
    public ActivityHubResponse hub() {
        String senior = retireeGuard.requireRetiree().userId();

        List<ActivityHubResponse.PhysicalActivity> physical = reviewRepository.statsByType().stream()
                .map(s -> new ActivityHubResponse.PhysicalActivity(s.activityTypeId(), s.activityType(),
                        s.category(), round(s.averageRating()), s.reviewCount(), s.recommendedCount(),
                        reviewRepository
                                .findTop3ByActivityTypeIdAndCommentIsNotNullOrderByReviewedAtDesc(s.activityTypeId())
                                .stream().map(PhysicalActivityReview::getComment).toList()))
                .toList();

        List<ActivityHubResponse.SocialActivity> social = activityRepository
                .findUpcomingWithRating(senior, LocalDateTime.now(clock)).stream()
                .map(row -> new ActivityHubResponse.SocialActivity((Long) row[0], (String) row[1],
                        (LocalDateTime) row[2], row[3] == null ? null : round((Double) row[3]), (Long) row[4]))
                .toList();

        List<String> circle = contactRepository.findByOwnerIdAndActiveTrue(senior).stream()
                .map(Contact::getLinkedUserId)
                .filter(Objects::nonNull)
                .filter(id -> !id.equals(senior))
                .distinct()
                .toList();
        List<CircleActivityStats> loved =
                circle.isEmpty() ? List.of() : reviewRepository.lovedBy(circle);

        List<String> suggestions = loved.stream()
                .filter(s -> s.relativesCount() >= 2)
                .filter(s -> social.stream().noneMatch(a -> a.title().equalsIgnoreCase(s.activityType())))
                .map(s -> "Organiser une sortie de groupe : " + s.activityType())
                .toList();

        return new ActivityHubResponse(physical, social,
                loved.stream()
                        .map(s -> new ActivityHubResponse.LovedActivity(s.activityType(), s.relativesCount(),
                                round(s.averageRating())))
                        .toList(),
                suggestions);
    }

    private static double round(Double value) {
        return value == null ? 0 : Math.round(value * 10) / 10.0;
    }
}
