package tn.esprit.ms2.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Nuit difficile signalee par Sleep & Wellness (MS4) via Kafka.
 * Physical Activity garde sa propre copie (pas d'acces a la base de MS4) :
 * le lendemain, seules des activites douces (LOW) sont recommandees.
 * eventId unique : un message recu deux fois n'est enregistre qu'une fois.
 */
@Entity
@Table(name = "sleep_recovery_signal",
        uniqueConstraints = @UniqueConstraint(name = "uk_sleep_signal_event", columnNames = "eventId"),
        indexes = @Index(name = "idx_sleep_signal_user_date", columnList = "userId, sleepDate"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SleepRecoverySignal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String eventId;

    @Column(nullable = false, length = 100)
    private String userId;

    /** Date de la nuit (date du coucher, comme dans MS4). */
    @Column(nullable = false)
    private LocalDate sleepDate;

    private Integer sleepQuality;

    private Integer nightWakings;

    private Integer durationMinutes;

    @Column(nullable = false)
    private Instant receivedAt;
}
