package tn.esprit.ms2.audit;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Trace d'une modification faite dans Physical Activity (remplie par AuditAspect). */
@Entity
@Table(name = "audit_entry", indexes = @Index(name = "idx_audit_occurred", columnList = "occurredAt"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Instant occurredAt;

    /** sub Keycloak, "tache-planifiee" ou "anonyme" (securite desactivee). */
    @Column(nullable = false, length = 100)
    private String actor;

    /** Nom de la methode : create, update, delete, changeStatus, giveFeedback, assign... */
    @Column(nullable = false, length = 60)
    private String action;

    /** Ressource concernee : ActivitySession, MobilityAlert, Category... */
    @Column(nullable = false, length = 60)
    private String resource;

    private Long resourceId;

    private boolean success;

    /** Message d'erreur si l'operation a echoue. */
    @Column(length = 500)
    private String error;
}
