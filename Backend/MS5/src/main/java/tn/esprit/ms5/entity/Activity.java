package tn.esprit.ms5.entity;

import java.time.Instant;
import java.time.LocalDateTime;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import tn.esprit.ms5.entity.enums.ActivityCategory;
import tn.esprit.ms5.entity.enums.ActivityStatus;
import tn.esprit.ms5.entity.enums.ActivityType;
import tn.esprit.ms5.entity.enums.ActivityVisibility;
import tn.esprit.ms5.entity.enums.UserRole;

/**
 * Activite sociale du catalogue. Jamais supprimee physiquement (statuts SCHEDULED, COMPLETED, CANCELLED).
 *
 * L'organisateur (id, nom, role) est copie depuis l'utilisateur authentifie a la creation et ne change
 * plus : pas de setter. Il en va de meme pour la visibilite. organizerRole est un UserRole (jamais ADMIN).
 * Dates de l'activite en heure locale de Tunis (LocalDateTime) ; createdAt/updatedAt en Instant (UTC).
 *
 * Les compteurs (participations acceptees, demandes en attente, avis) ne sont PAS des colonnes : T4 les
 * calculera avec des requetes sur Participation et Review. T4 ajoutera un @ManyToOne vers Activity
 * dans ces entites, donc cette classe n'aura pas besoin de changer.
 *
 * Contraintes PostgreSQL (non exprimables autrement) : voir @Table ci-dessous. Le caractere
 * "debut dans le futur" depend de l'horloge : il est verifie par le service, pas par la base.
 */
@Entity
@Table(name = "activity",
        indexes = {
                @Index(name = "idx_activity_catalog_start", columnList = "visibility, status, start_date_time"),
                @Index(name = "idx_activity_catalog_end", columnList = "visibility, status, end_date_time"),
                @Index(name = "idx_activity_organizer", columnList = "organizer_id"),
                @Index(name = "idx_activity_category", columnList = "category"),
                @Index(name = "idx_activity_type", columnList = "activity_type")
        },
        check = {
                @CheckConstraint(name = "ck_activity_end_after_start",
                        constraint = "end_date_time > start_date_time"),
                @CheckConstraint(name = "ck_activity_capacity_min",
                        constraint = "max_capacity >= 1"),
                @CheckConstraint(name = "ck_activity_organizer_role",
                        constraint = "organizer_role IN ('RETIREE', 'CAREGIVER', 'SPECIALIST')"),
                @CheckConstraint(name = "ck_activity_specialist_catalog",
                        constraint = "organizer_role <> 'SPECIALIST' OR visibility = 'CATALOG'")
        })
public class Activity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "organizer_id", nullable = false, length = 100, updatable = false)
    private String organizerId;

    /** Copie du nom de l'organisateur (lu dans le token a la creation). */
    @Column(name = "organizer_name", nullable = false, length = 200, updatable = false)
    private String organizerName;

    @Enumerated(EnumType.STRING)
    @Column(name = "organizer_role", nullable = false, length = 20, updatable = false)
    private UserRole organizerRole;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 30)
    private ActivityCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "activity_type", nullable = false, length = 30)
    private ActivityType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false, length = 20, updatable = false)
    private ActivityVisibility visibility;

    /** Lieu precis (adresse, salle...). Facultatif. */
    @Column(name = "location", length = 200)
    private String location;

    /** Ville, utilisee par le filtre du catalogue. Facultative (ex. rencontre en visio). */
    @Column(name = "city", length = 100)
    private String city;

    @Column(name = "start_date_time", nullable = false)
    private LocalDateTime startDateTime;

    @Column(name = "end_date_time", nullable = false)
    private LocalDateTime endDateTime;

    @Column(name = "max_capacity", nullable = false)
    private Integer maxCapacity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ActivityStatus status = ActivityStatus.SCHEDULED;

    /** Verrouillage optimiste : Hibernate l'incremente a chaque modification et refuse les ecritures obsoletes. */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Activity() {
        // requis par JPA
    }

    public Activity(String organizerId, String organizerName, UserRole organizerRole, String title,
                    ActivityCategory category, ActivityType type, ActivityVisibility visibility,
                    LocalDateTime startDateTime, LocalDateTime endDateTime, Integer maxCapacity) {
        this.organizerId = organizerId;
        this.organizerName = organizerName;
        this.organizerRole = organizerRole;
        this.title = title;
        this.category = category;
        this.type = type;
        this.visibility = visibility;
        this.startDateTime = startDateTime;
        this.endDateTime = endDateTime;
        this.maxCapacity = maxCapacity;
    }

    public Long getId() { return id; }
    public String getOrganizerId() { return organizerId; }
    public String getOrganizerName() { return organizerName; }
    public UserRole getOrganizerRole() { return organizerRole; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public ActivityCategory getCategory() { return category; }
    public void setCategory(ActivityCategory category) { this.category = category; }
    public ActivityType getType() { return type; }
    public void setType(ActivityType type) { this.type = type; }
    public ActivityVisibility getVisibility() { return visibility; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public LocalDateTime getStartDateTime() { return startDateTime; }
    public void setStartDateTime(LocalDateTime startDateTime) { this.startDateTime = startDateTime; }
    public LocalDateTime getEndDateTime() { return endDateTime; }
    public void setEndDateTime(LocalDateTime endDateTime) { this.endDateTime = endDateTime; }
    public Integer getMaxCapacity() { return maxCapacity; }
    public void setMaxCapacity(Integer maxCapacity) { this.maxCapacity = maxCapacity; }
    public ActivityStatus getStatus() { return status; }
    public void setStatus(ActivityStatus status) { this.status = status; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Activity other && id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Activity.class.hashCode();
    }
}