package tn.esprit.ms5.entity;

import java.time.Instant;
import java.time.LocalDateTime;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import tn.esprit.ms5.entity.enums.DataSource;
import tn.esprit.ms5.entity.enums.InteractionType;

/**
 * Echange social reellement effectue (jamais planifie). Conservee meme si le contact est desactive.
 * Trois origines : saisie manuelle (MANUAL), derivee d'une visite terminee (DERIVED, visit renseignee),
 * derivee d'une participation acceptee a une activite terminee (DERIVED, participation renseignee, T5).
 * Jamais liee a une visite ET a une participation. Une interaction n'est jamais modifiee : pas de setters.
 */
@Entity
@Table(name = "interaction",
        indexes = {
                @Index(name = "idx_interaction_owner_occurred", columnList = "owner_id, occurred_at"),
                @Index(name = "idx_interaction_contact", columnList = "contact_id")
        },
        check = {
                @CheckConstraint(name = "ck_interaction_duration_positive",
                        constraint = "duration_minutes IS NULL OR duration_minutes > 0"),
                @CheckConstraint(name = "ck_interaction_single_origin",
                        constraint = "visit_id IS NULL OR participation_id IS NULL"),
                @CheckConstraint(name = "ck_interaction_derived_iff_linked",
                        constraint = "(source = 'DERIVED' AND (visit_id IS NOT NULL OR participation_id IS NOT NULL)) "
                                + "OR (source <> 'DERIVED' AND visit_id IS NULL AND participation_id IS NULL)")
        })
public class Interaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false, length = 100, updatable = false)
    private String ownerId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contact_id", updatable = false,
            foreignKey = @ForeignKey(name = "fk_interaction_contact"))
    @OnDelete(action = OnDeleteAction.RESTRICT)
    private Contact contact;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "visit_id", unique = true, updatable = false,
            foreignKey = @ForeignKey(name = "fk_interaction_visit"))
    @OnDelete(action = OnDeleteAction.RESTRICT)
    private Visit visit;

    /** T5 : renseignee pour une interaction derivee d'une participation (au plus une par participation). */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "participation_id", unique = true, updatable = false,
            foreignKey = @ForeignKey(name = "fk_interaction_participation"))
    @OnDelete(action = OnDeleteAction.RESTRICT)
    private Participation participation;

    @Enumerated(EnumType.STRING)
    @Column(name = "interaction_type", nullable = false, length = 20, updatable = false)
    private InteractionType type;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private LocalDateTime occurredAt;

    @Column(name = "duration_minutes", updatable = false)
    private Integer durationMinutes;

    @Column(name = "notes", length = 500, updatable = false)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 20, updatable = false)
    private DataSource source;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Interaction() {
        // requis par JPA
    }

    public Interaction(String ownerId, Contact contact, Visit visit, InteractionType type,
                       LocalDateTime occurredAt, Integer durationMinutes, String notes, DataSource source,
                       Instant createdAt) {
        this.ownerId = ownerId;
        this.contact = contact;
        this.visit = visit;
        this.type = type;
        this.occurredAt = occurredAt;
        this.durationMinutes = durationMinutes;
        this.notes = notes;
        this.source = source;
        this.createdAt = createdAt;
    }

    /** T5 : interaction derivee d'une participation (visit = null, source DERIVED). */
    public Interaction(String ownerId, Contact contact, Participation participation, InteractionType type,
                       LocalDateTime occurredAt, Integer durationMinutes, DataSource source, Instant createdAt) {
        this(ownerId, contact, (Visit) null, type, occurredAt, durationMinutes, null, source, createdAt);
        this.participation = participation;
    }

    public Long getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public Contact getContact() { return contact; }
    public Visit getVisit() { return visit; }
    public Participation getParticipation() { return participation; }
    public InteractionType getType() { return type; }
    public LocalDateTime getOccurredAt() { return occurredAt; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public String getNotes() { return notes; }
    public DataSource getSource() { return source; }
    public Instant getCreatedAt() { return createdAt; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Interaction other && id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Interaction.class.hashCode();
    }
}