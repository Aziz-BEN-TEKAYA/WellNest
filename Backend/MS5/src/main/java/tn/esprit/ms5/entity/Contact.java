package tn.esprit.ms5.entity;

import java.time.Instant;

import org.hibernate.annotations.ColumnDefault;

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
import tn.esprit.ms5.entity.enums.ContactType;

/**
 * Un proche, aidant ou contact d'un retraite. Appartient a UN retraite (ownerId).
 *
 * IMPORTANT : un contact n'a AUCUN droit par lui-meme. L'acces a une information n'existe
 * que s'il y a une SharingPermission granted = true pour la categorie concernee.
 *
 * Pas de suppression physique : on desactive (active = false).
 * Index unique partiel (owner_id, lower(email)) WHERE active : non exprimable en JPA,
 * voir src/main/resources/db/postgresql/constraints.sql.
 *
 * ownerId et linkedUserId sont des String : type de l'identifiant utilisateur partage
 * A CONFIRMER avec l'equipe. Aucune relation JPA vers un utilisateur d'un autre microservice.
 */
@Entity
@Table(name = "contact",
        indexes = @Index(name = "idx_contact_owner", columnList = "owner_id"),
        check = @CheckConstraint(name = "ck_contact_phone_or_email",
                constraint = "(phone IS NOT NULL AND trim(phone) <> '') OR (email IS NOT NULL AND trim(email) <> '')"))
public class Contact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false, length = 100, updatable = false)
    private String ownerId;

    /** Copie du nom du retraite (lu dans le token a la creation), utile aux aidants. */
    @Column(name = "owner_name", nullable = false, length = 200)
    private String ownerName;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(name = "relation_label", length = 100)
    private String relationLabel;

    @Enumerated(EnumType.STRING)
    @Column(name = "contact_type", nullable = false, length = 30)
    private ContactType contactType;

    @Column(name = "caregiver", nullable = false)
    @ColumnDefault("false")
    private boolean caregiver = false;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "email", length = 254)
    private String email;

    /** Identifiant du compte WellNest de ce proche, s'il en a un (sinon null). */
    @Column(name = "linked_user_id", length = 100)
    private String linkedUserId;

    @Column(name = "active", nullable = false)
    @ColumnDefault("true")
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Contact() {
        // requis par JPA
    }

    public Contact(String ownerId, String ownerName, String firstName, String lastName, ContactType contactType) {
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.firstName = firstName;
        this.lastName = lastName;
        this.contactType = contactType;
    }

    public Long getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public String getOwnerName() { return ownerName; }
    public void setOwnerName(String ownerName) { this.ownerName = ownerName; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getRelationLabel() { return relationLabel; }
    public void setRelationLabel(String relationLabel) { this.relationLabel = relationLabel; }
    public ContactType getContactType() { return contactType; }
    public void setContactType(ContactType contactType) { this.contactType = contactType; }
    public boolean isCaregiver() { return caregiver; }
    public void setCaregiver(boolean caregiver) { this.caregiver = caregiver; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getLinkedUserId() { return linkedUserId; }
    public void setLinkedUserId(String linkedUserId) { this.linkedUserId = linkedUserId; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    @Override
    public boolean equals(Object o) {
        return o instanceof Contact other && id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Contact.class.hashCode();
    }
}
