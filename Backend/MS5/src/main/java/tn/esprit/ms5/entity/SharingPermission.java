package tn.esprit.ms5.entity;

import java.time.Instant;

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
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import tn.esprit.ms5.entity.enums.DataCategory;

/**
 * Autorisation de partage : UNE ligne par (contact, categorie). La ligne naît au premier octroi
 * puis bascule entre granted = true (revokedAt vide) et granted = false (revokedAt renseigne).
 * Exiger que le contact ait un linkedUserId est une regle de SERVICE (compare deux colonnes de
 * la meme ligne Contact : non exprimable ici sans jointure).
 * Relation unidirectionnelle (Permission -> Contact) : pas de liste cote Contact.
 */
@Entity
@Table(name = "sharing_permission",
        uniqueConstraints = @UniqueConstraint(name = "uq_sharing_permission_contact_category",
                columnNames = { "contact_id", "category" }),
        check = {
                @CheckConstraint(name = "ck_sharing_permission_granted_no_revoked",
                        constraint = "granted = false OR revoked_at IS NULL"),
                @CheckConstraint(name = "ck_sharing_permission_revoked_has_date",
                        constraint = "granted = true OR revoked_at IS NOT NULL")
        })
public class SharingPermission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contact_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_sharing_permission_contact"))
    @OnDelete(action = OnDeleteAction.RESTRICT)
    private Contact contact;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 30, updatable = false)
    private DataCategory category;

    @Column(name = "granted", nullable = false)
    private boolean granted;

    /** Date du premier octroi (la ligne naît a ce moment). */
    @Column(name = "granted_at", nullable = false)
    private Instant grantedAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected SharingPermission() {
        // requis par JPA
    }

    public SharingPermission(Contact contact, DataCategory category, boolean granted,
                             Instant grantedAt, Instant revokedAt, Instant updatedAt) {
        this.contact = contact;
        this.category = category;
        this.granted = granted;
        this.grantedAt = grantedAt;
        this.revokedAt = revokedAt;
        this.updatedAt = updatedAt;
    }

    public Long getId() { return id; }
    public Contact getContact() { return contact; }
    public DataCategory getCategory() { return category; }
    public boolean isGranted() { return granted; }
    public void setGranted(boolean granted) { this.granted = granted; }
    public Instant getGrantedAt() { return grantedAt; }
    public void setGrantedAt(Instant grantedAt) { this.grantedAt = grantedAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public void setRevokedAt(Instant revokedAt) { this.revokedAt = revokedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    @Override
    public boolean equals(Object o) {
        return o instanceof SharingPermission other && id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return SharingPermission.class.hashCode();
    }
}
