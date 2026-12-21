package tn.esprit.ms5.entity;

import java.time.Instant;

import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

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
import tn.esprit.ms5.entity.enums.ConsentAction;

/**
 * Trace d'un octroi ou d'une revocation. AJOUT SEUL :
 *  - @Immutable : Hibernate ignore toute modification ;
 *  - aucun setter, colonnes updatable = false ;
 *  - ConsentHistoryRepository n'expose ni delete ni update.
 * performedBy = identifiant du retraite, ou "SYSTEM" pour une revocation automatique.
 */
@Entity
@Immutable
@Table(name = "consent_history",
        indexes = @Index(name = "idx_consent_history_permission", columnList = "permission_id"))
public class ConsentHistory {

    public static final String SYSTEM = "SYSTEM";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "permission_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_consent_history_permission"))
    @OnDelete(action = OnDeleteAction.RESTRICT)
    private SharingPermission permission;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 20, updatable = false)
    private ConsentAction action;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "performed_by", nullable = false, length = 100, updatable = false)
    private String performedBy;

    protected ConsentHistory() {
        // requis par JPA
    }

    public ConsentHistory(SharingPermission permission, ConsentAction action, Instant occurredAt,
                          String performedBy) {
        this.permission = permission;
        this.action = action;
        this.occurredAt = occurredAt;
        this.performedBy = performedBy;
    }

    public Long getId() { return id; }
    public SharingPermission getPermission() { return permission; }
    public ConsentAction getAction() { return action; }
    public Instant getOccurredAt() { return occurredAt; }
    public String getPerformedBy() { return performedBy; }

    @Override
    public boolean equals(Object o) {
        return o instanceof ConsentHistory other && id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return ConsentHistory.class.hashCode();
    }
}
