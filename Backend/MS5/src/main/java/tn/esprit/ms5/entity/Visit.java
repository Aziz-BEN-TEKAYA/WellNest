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
import jakarta.persistence.Table;
import tn.esprit.ms5.entity.enums.VisitStatus;

/**
 * Visite planifiee avec un contact. Jamais supprimee physiquement (statuts PLANNED, COMPLETED, CANCELLED).
 * ownerId est copie du contact a la creation : il sert a isoler les requetes par retraite.
 * Dates de visite en heure locale de Tunis (LocalDateTime) ; createdAt/updatedAt en Instant (UTC).
 */
@Entity
@Table(name = "visit",
        indexes = {
                @Index(name = "idx_visit_owner_start", columnList = "owner_id, scheduled_start"),
                @Index(name = "idx_visit_contact", columnList = "contact_id")
        },
        check = @CheckConstraint(name = "ck_visit_end_after_start",
                constraint = "scheduled_end IS NULL OR scheduled_end > scheduled_start"))
public class Visit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contact_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_visit_contact"))
    @OnDelete(action = OnDeleteAction.RESTRICT)
    private Contact contact;

    @Column(name = "owner_id", nullable = false, length = 100, updatable = false)
    private String ownerId;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "scheduled_start", nullable = false)
    private LocalDateTime scheduledStart;

    @Column(name = "scheduled_end")
    private LocalDateTime scheduledEnd;

    @Column(name = "location", length = 200)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private VisitStatus status = VisitStatus.PLANNED;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Visit() {
        // requis par JPA
    }

    public Visit(Contact contact, String title, LocalDateTime scheduledStart) {
        this.contact = contact;
        this.ownerId = contact.getOwnerId();
        this.title = title;
        this.scheduledStart = scheduledStart;
    }

    public Long getId() { return id; }
    public Contact getContact() { return contact; }
    public String getOwnerId() { return ownerId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDateTime getScheduledStart() { return scheduledStart; }
    public void setScheduledStart(LocalDateTime scheduledStart) { this.scheduledStart = scheduledStart; }
    public LocalDateTime getScheduledEnd() { return scheduledEnd; }
    public void setScheduledEnd(LocalDateTime scheduledEnd) { this.scheduledEnd = scheduledEnd; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public VisitStatus getStatus() { return status; }
    public void setStatus(VisitStatus status) { this.status = status; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Visit other && id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Visit.class.hashCode();
    }
}