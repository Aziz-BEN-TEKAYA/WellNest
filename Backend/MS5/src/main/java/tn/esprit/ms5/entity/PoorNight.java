package tn.esprit.ms5.entity;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Nuit difficile recue de MS4. On ne garde que le strict necessaire pour compter. */
@Entity
@Table(name = "poor_night",
        indexes = @Index(name = "idx_poor_night_user_date", columnList = "user_id, sleep_date"),
        uniqueConstraints = @UniqueConstraint(name = "uk_poor_night_record", columnNames = "sleep_record_id"))
public class PoorNight {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, length = 100, updatable = false)
    private String userId;

    @Column(name = "sleep_date", nullable = false, updatable = false)
    private LocalDate sleepDate;

    @Column(name = "sleep_record_id", nullable = false, updatable = false)
    private Long sleepRecordId;

    /** Vrai pour la nuit qui a declenche une alerte. */
    @Column(name = "alert_triggered", nullable = false)
    private boolean alertTriggered;

    protected PoorNight() {
        // requis par JPA
    }

    public PoorNight(String userId, LocalDate sleepDate, Long sleepRecordId) {
        this.userId = userId;
        this.sleepDate = sleepDate;
        this.sleepRecordId = sleepRecordId;
    }

    public void markAlertTriggered() {
        this.alertTriggered = true;
    }
}
