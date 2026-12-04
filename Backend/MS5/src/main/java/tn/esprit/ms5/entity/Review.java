package tn.esprit.ms5.entity;

import java.time.Instant;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * Avis d'un participant, lie a sa participation (UML : Participation 1 -> 0..1 Review). L'activite se deduit
 * de la participation (pas de cle etrangere en double). authorName : "Prenom + initiale". Seule suppression
 * physique de MS5 : un auteur peut retirer son avis.
 */
@Entity
@Table(name = "review",
        check = @CheckConstraint(name = "ck_review_rating", constraint = "rating BETWEEN 1 AND 5"))
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "participation_id", nullable = false, unique = true, updatable = false)
    private Participation participation;

    @Column(name = "author_name", nullable = false, length = 200, updatable = false)
    private String authorName;

    @Column(name = "rating", nullable = false)
    private Integer rating;

    @Column(name = "comment", length = 1000)
    private String comment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Review() {
        // requis par JPA
    }

    public Review(Participation participation, String authorName, Integer rating) {
        this.participation = participation;
        this.authorName = authorName;
        this.rating = rating;
    }

    public Long getId() { return id; }
    public Participation getParticipation() { return participation; }
    public String getAuthorName() { return authorName; }
    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Review other && id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Review.class.hashCode();
    }
}