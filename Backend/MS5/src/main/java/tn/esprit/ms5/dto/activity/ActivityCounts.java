package tn.esprit.ms5.dto.activity;

/** Compteurs calcules (jamais stockes) d'une activite. */
public record ActivityCounts(int acceptedParticipationCount, int pendingRequestCount, int reviewCount) {

    public static final ActivityCounts ZERO = new ActivityCounts(0, 0, 0);
}