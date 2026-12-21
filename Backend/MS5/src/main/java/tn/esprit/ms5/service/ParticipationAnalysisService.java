package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.ms5.config.security.CurrentUser;
import tn.esprit.ms5.dto.analysis.ParticipationAnalysisResponse;
import tn.esprit.ms5.entity.ParticipationAnalysis;
import tn.esprit.ms5.entity.enums.DataQuality;
import tn.esprit.ms5.entity.enums.ParticipationTrend;
import tn.esprit.ms5.exception.BadRequestException;
import tn.esprit.ms5.exception.ConflictException;
import tn.esprit.ms5.exception.ResourceNotFoundException;
import tn.esprit.ms5.mapper.ParticipationAnalysisMapper;
import tn.esprit.ms5.repository.InteractionRepository;
import tn.esprit.ms5.repository.ParticipationAnalysisRepository;

/**
 * T5.2 : analyse de la frequence des interactions du retraite CONNECTE (jamais d'ownerId fourni par le client).
 *
 * Bornes (heure de Tunis, intervalles [debut, fin[ sans chevauchement), periodEnd = aujourd'hui :
 *  - fenetre courante : [periodEnd - 29 j a 00:00 ; periodEnd + 1 j a 00:00[
 *  - reference : 3 tranches de 30 jours juste avant periodStart ; baselineAverage = somme / 3
 * Qualite : INSUFFICIENT si aucune interaction dans la reference ; COMPLETE si au moins une dans chacune
 * des 3 tranches ; sinon PARTIAL.
 * Tendance : > +10 % INCREASING, < -10 % DECREASING, sinon STABLE (+-10 % inclus) ;
 * INSUFFICIENT_DATA (variation nulle) si la moyenne de reference vaut 0.
 */
@Service
public class ParticipationAnalysisService {

    public static final int DEFAULT_WINDOW_DAYS = 30;
    private static final int BASELINE_BLOCKS = 3;
    private static final double THRESHOLD_PERCENT = 10.0;

    private final ParticipationAnalysisRepository analysisRepository;
    private final InteractionRepository interactionRepository;
    private final ParticipationAnalysisMapper mapper;
    private final RetireeGuard retireeGuard;
    private final Clock clock;

    public ParticipationAnalysisService(ParticipationAnalysisRepository analysisRepository,
                                        InteractionRepository interactionRepository,
                                        ParticipationAnalysisMapper mapper,
                                        RetireeGuard retireeGuard,
                                        Clock clock) {
        this.analysisRepository = analysisRepository;
        this.interactionRepository = interactionRepository;
        this.mapper = mapper;
        this.retireeGuard = retireeGuard;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ParticipationAnalysisResponse getLatest() {
        CurrentUser owner = retireeGuard.requireRetiree();
        return analysisRepository.findFirstByOwnerIdOrderByPeriodEndDescComputedAtDesc(owner.userId())
                .map(mapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucune analyse disponible : lancez d'abord un recalcul"));
    }

    @Transactional(readOnly = true)
    public List<ParticipationAnalysisResponse> history() {
        CurrentUser owner = retireeGuard.requireRetiree();
        return analysisRepository.findByOwnerIdOrderByPeriodEndDescIdDesc(owner.userId()).stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional
    public ParticipationAnalysisResponse recompute(Integer windowDays) {
        CurrentUser owner = retireeGuard.requireRetiree();
        int window = windowDays == null ? DEFAULT_WINDOW_DAYS : windowDays;
        if (window != DEFAULT_WINDOW_DAYS) {
            throw new BadRequestException("Seule la fenetre de " + DEFAULT_WINDOW_DAYS + " jours est disponible");
        }
        String ownerId = owner.userId();
        LocalDate periodEnd = LocalDate.now(clock);
        LocalDate periodStart = periodEnd.minusDays(window - 1L);
        LocalDateTime windowFrom = periodStart.atStartOfDay();
        LocalDateTime windowTo = periodEnd.plusDays(1).atStartOfDay();

        int total = (int) interactionRepository.countInRange(ownerId, windowFrom, windowTo);
        int visits = (int) interactionRepository.countVisitsInRange(ownerId, windowFrom, windowTo);
        int activities = (int) interactionRepository.countActivitiesInRange(ownerId, windowFrom, windowTo);

        long baselineSum = 0;
        int blocksWithData = 0;
        for (int i = BASELINE_BLOCKS; i >= 1; i--) {
            LocalDateTime from = windowFrom.minusDays((long) window * i);
            LocalDateTime to = windowFrom.minusDays((long) window * (i - 1));
            long count = interactionRepository.countInRange(ownerId, from, to);
            baselineSum += count;
            if (count > 0) {
                blocksWithData++;
            }
        }
        double baselineAverage = baselineSum / (double) BASELINE_BLOCKS;

        DataQuality quality;
        ParticipationTrend trend;
        Double variation = null;
        if (baselineSum == 0) {
            quality = DataQuality.INSUFFICIENT;
            trend = ParticipationTrend.INSUFFICIENT_DATA;
        } else {
            quality = blocksWithData == BASELINE_BLOCKS ? DataQuality.COMPLETE : DataQuality.PARTIAL;
            double raw = (total - baselineAverage) / baselineAverage * 100.0;
            trend = raw > THRESHOLD_PERCENT ? ParticipationTrend.INCREASING
                    : raw < -THRESHOLD_PERCENT ? ParticipationTrend.DECREASING
                    : ParticipationTrend.STABLE;
            variation = round2(raw);
        }

        ParticipationAnalysis analysis = analysisRepository
                .findByOwnerIdAndPeriodEndAndWindowDays(ownerId, periodEnd, window)
                .orElseGet(() -> new ParticipationAnalysis(ownerId, periodEnd, window));
        analysis.applyResult(periodStart, total, visits, activities, round2(baselineAverage), variation,
                trend, quality, Instant.now(clock));
        try {
            return mapper.toResponse(analysisRepository.saveAndFlush(analysis));
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("Un recalcul est deja en cours, reessayez dans un instant");
        }
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}