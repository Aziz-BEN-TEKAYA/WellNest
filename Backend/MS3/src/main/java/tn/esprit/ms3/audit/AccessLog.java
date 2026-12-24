package tn.esprit.ms3.audit;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Une consultation des donnees de sante d'un senior : qui, quoi, quand, et si elle a ete autorisee. */
@Entity
@Getter
@Setter
@Table(indexes = @Index(columnList = "targetUserId"))
public class AccessLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Senior dont les donnees sont consultees. */
    private String targetUserId;

    /** Personne ou service qui consulte ("sub" du token, ou "anonyme" sans securite). */
    private String actorId;

    /** Roles de l'appelant au moment de l'acces, ex. "CAREGIVER". */
    private String actorRoles;

    /** Donnee consultee, ex. « Allergies ». */
    private String resource;

    private boolean granted;

    private LocalDateTime accessedAt;
}
