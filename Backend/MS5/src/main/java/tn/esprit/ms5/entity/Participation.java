package tn.esprit.ms5.entity;

import java.time.Instant;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import tn.esprit.ms5.entity.enums.ParticipationOrigin;
import tn.esprit.ms5.entity.enums.ParticipationStatus;
import tn.esprit.ms5.entity.enums.UserRole;

/**
 * Lien entre une activite et une personne : demande (REQUEST) ou invitation (INVITATION), puis inscription.
 * Quatre cas (UML) :
 *  A. demande d'un retraite : participantUserId, pas de contact, REQUEST
 *  B. proche avec compte invite depuis un contact : participantUserId (= contact.linkedUserId) + contact
 *  C. proche sans compte : contact seul (participantUserId et participantRole vides), l'organisateur repond
 *  D. aidant qui invite "son" retraite : participantUserId, pas de contact, role RETIREE, INVITATION
 * Jamais supprimee physiquement. Le verrouillage optimiste (version) protege les reponses simultanees.
 */
@Entity
@Table(name = "participation",
        indexes = {
                @Index(name = "idx_participation_activity_status", columnList = "activity_id, status"),
                @Index(name = "idx_participation_user", columnList = "participant_user_id"),
                @Index(name = "idx_participation_contact", columnList = "contact_id")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_participation_activity_user",
                        columnNames = {"activity_id", "participant_user_id"}),
                @UniqueConstraint(name = "uk_participation_activity_contact",
                        columnNames = {"activity_id", "contact_id"})
        },
        check = {
                @CheckConstraint(name = "ck_participation_user_or_contact",
                        constraint = "participant_user_id IS NOT NULL OR contact_id IS NOT NULL"),
                @CheckConstraint(name = "ck_participation_role_iff_user",
                        constraint = "(participant_user_id IS NULL AND participant_role IS NULL) "
                                + "OR (participant_user_id IS NOT NULL AND participant_role IS NOT NULL)"),
                @CheckConstraint(name = "ck_participation_role_values",
                        constraint = "participant_role IN ('RETIREE', 'CAREGIVER')"),
                @CheckConstraint(name = "ck_participation_contact_invitation",
                        constraint = "contact_id IS NULL OR origin = 'INVITATION'"),
                @CheckConstraint(name = "ck_participation_request_retiree",
                        constraint = "origin <> 'REQUEST' OR participant_role = 'RETIREE'"),
                @CheckConstraint(name = "ck_participation_pending_iff_no_response",
                        constraint = "(status = 'PENDING' AND responded_at IS NULL) "
                                + "OR (status <> 'PENDING' AND responded_at IS NOT NULL)")
        })
public class Participation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "activity_id", nullable = false, updatable = false)
    private Activity activity;

    /** Present pour les invitations issues d'un carnet de contacts (cas B et C). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contact_id", updatable = false)
    private Contact contact;

    /** Identifiant du compte du participant ; vide pour un proche sans compte (cas C). */
    @Column(name = "participant_user_id", length = 100, updatable = false)
    private String participantUserId;

    /** Copie du nom (un token ne decrit que l'utilisateur connecte). */
    @Column(name = "participant_name", nullable = false, length = 200, updatable = false)
    private String participantName;

    @Enumerated(EnumType.STRING)
    @Column(name = "participant_role", length = 20, updatable = false)
    private UserRole participantRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "origin", nullable = false, length = 20, updatable = false)
    private ParticipationOrigin origin;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ParticipationStatus status = ParticipationStatus.PENDING;

    @Column(name = "message", length = 300, updatable = false)
    private String message;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private Instant requestedAt;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected Participation() {
        // requis par JPA
    }

    public Participation(Activity activity, Contact contact, String participantUserId, String participantName,
                         UserRole participantRole, ParticipationOrigin origin, String message, Instant requestedAt) {
        this.activity = activity;
        this.contact = contact;
        this.participantUserId = participantUserId;
        this.participantName = participantName;
        this.participantRole = participantRole;
        this.origin = origin;
        this.message = message;
        this.requestedAt = requestedAt;
    }

    public Long getId() { return id; }
    public Activity getActivity() { return activity; }
    public Contact getContact() { return contact; }
    public String getParticipantUserId() { return participantUserId; }
    public String getParticipantName() { return participantName; }
    public UserRole getParticipantRole() { return participantRole; }
    public ParticipationOrigin getOrigin() { return origin; }
    public ParticipationStatus getStatus() { return status; }
    public void setStatus(ParticipationStatus status) { this.status = status; }
    public String getMessage() { return message; }
    public Instant getRequestedAt() { return requestedAt; }
    public Instant getRespondedAt() { return respondedAt; }
    public void setRespondedAt(Instant respondedAt) { this.respondedAt = respondedAt; }
    public Long getVersion() { return version; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Participation other && id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Participation.class.hashCode();
    }
}