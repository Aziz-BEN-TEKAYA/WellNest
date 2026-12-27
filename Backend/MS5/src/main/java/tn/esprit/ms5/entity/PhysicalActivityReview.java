package tn.esprit.ms5.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Copie locale d'un avis MS2. Une seule ligne par seance : un avis modifie remplace l'ancien. */
@Entity
@Table(name = "physical_activity_review",
        indexes = @Index(name = "idx_par_type", columnList = "activity_type_id"),
        uniqueConstraints = @UniqueConstraint(name = "uk_par_session", columnNames = "session_id"))
public class PhysicalActivityReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, updatable = false)
    private Long sessionId;

    @Column(name = "user_id", nullable = false, length = 100)
    private String userId;

    @Column(name = "activity_type_id", nullable = false)
    private Long activityTypeId;

    @Column(name = "activity_type", nullable = false, length = 200)
    private String activityType;

    @Column(name = "category", length = 200)
    private String category;

    @Column(name = "intensity", length = 40)
    private String intensity;

    @Column(name = "rating", nullable = false)
    private int rating;

    @Column(name = "comment_text", length = 1000)
    private String comment;

    @Column(name = "recommended", nullable = false)
    private boolean recommended;

    @Column(name = "reviewed_at", nullable = false)
    private Instant reviewedAt;

    @Column(name = "last_event_id", nullable = false, length = 100)
    private String lastEventId;

    protected PhysicalActivityReview() {
        // requis par JPA
    }

    public PhysicalActivityReview(Long sessionId) {
        this.sessionId = sessionId;
    }

    public void apply(String userId, Long activityTypeId, String activityType, String category, String intensity,
                      int rating, String comment, boolean recommended, Instant reviewedAt, String eventId) {
        this.userId = userId;
        this.activityTypeId = activityTypeId;
        this.activityType = activityType;
        this.category = category;
        this.intensity = intensity;
        this.rating = rating;
        this.comment = comment;
        this.recommended = recommended;
        this.reviewedAt = reviewedAt;
        this.lastEventId = eventId;
    }

    public Instant getReviewedAt() { return reviewedAt; }

    public String getComment() { return comment; }
}
