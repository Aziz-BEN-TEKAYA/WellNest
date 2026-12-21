package tn.esprit.ms5.entity;

import java.time.Instant;
import java.time.LocalDate;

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
import jakarta.persistence.UniqueConstraint;
import tn.esprit.ms5.entity.enums.DataQuality;
import tn.esprit.ms5.entity.enums.ParticipationTrend;

/**
 * Analyse statistique de la frequence des interactions d'un retraite (T5.2). Une ligne par
 * (retraite, date de fin, fenetre) : un recalcul met la ligne a jour, sans doublon.
 * Ni diagnostic ni alerte : une absence d'enregistrement ne prouve pas une absence d'activite.
 */
@Entity
@Table(name = "participation_analysis",
        indexes = @Index(name = "idx_participation_analysis_owner_end", columnList = "owner_id, period_end"),
        uniqueConstraints = @UniqueConstraint(name = "uk_participation_analysis_owner_end_window",
                columnNames = {"owner_id", "period_end", "window_days"}),
        check = {
                @CheckConstraint(name = "ck_pa_period_order", constraint = "period_start <= period_end"),
                @CheckConstraint(name = "ck_pa_window_positive", constraint = "window_days > 0"),
                @CheckConstraint(name = "ck_pa_counts_nonneg",
                        constraint = "interaction_count >= 0 AND visit_count >= 0 AND activity_count >= 0"),
                @CheckConstraint(name = "ck_pa_quality_trend",
                        constraint = "(quality = 'INSUFFICIENT' AND trend = 'INSUFFICIENT_DATA') "
                                + "OR (quality <> 'INSUFFICIENT' AND trend <> 'INSUFFICIENT_DATA')"),
                @CheckConstraint(name = "ck_pa_no_variation_without_data",
                        constraint = "trend <> 'INSUFFICIENT_DATA' OR variation_percent IS NULL")
        })
public class ParticipationAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false, length = 100, updatable = false)
    private String ownerId;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "period_end", nullable = false, updatable = false)
    private LocalDate periodEnd;

    @Column(name = "window_days", nullable = false, updatable = false)
    private Integer windowDays;

    @Column(name = "interaction_count", nullable = false)
    private Integer interactionCount;

    @Column(name = "visit_count", nullable = false)
    private Integer visitCount;

    @Column(name = "activity_count", nullable = false)
    private Integer activityCount;

    @Column(name = "baseline_average", nullable = false)
    private Double baselineAverage;

    /** Nul si la moyenne de reference est 0 (division impossible). */
    @Column(name = "variation_percent")
    private Double variationPercent;

    @Enumerated(EnumType.STRING)
    @Column(name = "trend", nullable = false, length = 30)
    private ParticipationTrend trend;

    @Enumerated(EnumType.STRING)
    @Column(name = "quality", nullable = false, length = 20)
    private DataQuality quality;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt;

    protected ParticipationAnalysis() {
        // requis par JPA
    }

    public ParticipationAnalysis(String ownerId, LocalDate periodEnd, Integer windowDays) {
        this.ownerId = ownerId;
        this.periodEnd = periodEnd;
        this.windowDays = windowDays;
    }

    /** Remplace tous les resultats calcules (premier calcul comme recalcul). */
    public void applyResult(LocalDate periodStart, int interactionCount, int visitCount, int activityCount,
                            double baselineAverage, Double variationPercent, ParticipationTrend trend,
                            DataQuality quality, Instant computedAt) {
        this.periodStart = periodStart;
        this.interactionCount = interactionCount;
        this.visitCount = visitCount;
        this.activityCount = activityCount;
        this.baselineAverage = baselineAverage;
        this.variationPercent = variationPercent;
        this.trend = trend;
        this.quality = quality;
        this.computedAt = computedAt;
    }

    public Long getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public LocalDate getPeriodStart() { return periodStart; }
    public LocalDate getPeriodEnd() { return periodEnd; }
    public Integer getWindowDays() { return windowDays; }
    public Integer getInteractionCount() { return interactionCount; }
    public Integer getVisitCount() { return visitCount; }
    public Integer getActivityCount() { return activityCount; }
    public Double getBaselineAverage() { return baselineAverage; }
    public Double getVariationPercent() { return variationPercent; }
    public ParticipationTrend getTrend() { return trend; }
    public DataQuality getQuality() { return quality; }
    public Instant getComputedAt() { return computedAt; }

    @Override
    public boolean equals(Object o) {
        return o instanceof ParticipationAnalysis other && id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return ParticipationAnalysis.class.hashCode();
    }
}