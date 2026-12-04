package tn.esprit.ms5.service;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.ms5.dto.activity.ActivityCounts;
import tn.esprit.ms5.entity.enums.ParticipationOrigin;
import tn.esprit.ms5.entity.enums.ParticipationStatus;
import tn.esprit.ms5.repository.ParticipationCountRow;
import tn.esprit.ms5.repository.ParticipationRepository;
import tn.esprit.ms5.repository.ReviewCountRow;
import tn.esprit.ms5.repository.ReviewRepository;

/**
 * Calcule les compteurs de T3 avec DEUX requetes groupees pour toute une liste d'activites (pas de N+1).
 * acceptedParticipationCount : participations ACCEPTED.
 * pendingRequestCount : demandes (origine REQUEST) encore PENDING ; les invitations en attente ne sont pas des demandes.
 * reviewCount : avis des participations de l'activite.
 */
@Service
public class ActivityCountService {

    private final ParticipationRepository participationRepository;
    private final ReviewRepository reviewRepository;

    public ActivityCountService(ParticipationRepository participationRepository, ReviewRepository reviewRepository) {
        this.participationRepository = participationRepository;
        this.reviewRepository = reviewRepository;
    }

    /** Les activites sans aucune donnee sont absentes de la map : l'appelant utilise ActivityCounts.ZERO. */
    @Transactional(readOnly = true)
    public Map<Long, ActivityCounts> countsFor(Collection<Long> activityIds) {
        if (activityIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, int[]> totals = new HashMap<>();
        for (ParticipationCountRow row : participationRepository.countByActivityIds(activityIds)) {
            int[] counts = totals.computeIfAbsent(row.activityId(), id -> new int[3]);
            if (row.status() == ParticipationStatus.ACCEPTED) {
                counts[0] += row.total().intValue();
            } else if (row.status() == ParticipationStatus.PENDING && row.origin() == ParticipationOrigin.REQUEST) {
                counts[1] += row.total().intValue();
            }
        }
        for (ReviewCountRow row : reviewRepository.countByActivityIds(activityIds)) {
            totals.computeIfAbsent(row.activityId(), id -> new int[3])[2] = row.total().intValue();
        }
        Map<Long, ActivityCounts> result = new HashMap<>();
        totals.forEach((id, c) -> result.put(id, new ActivityCounts(c[0], c[1], c[2])));
        return result;
    }
}