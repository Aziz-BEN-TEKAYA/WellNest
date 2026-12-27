package tn.esprit.ms5.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tn.esprit.ms5.dto.export.AiExportRow;
import tn.esprit.ms5.repository.InteractionRepository;

/** Nombre d'echanges reels par senior et par jour, pour l'AI Engine. */
@Service
public class AiExportService {

    private final InteractionRepository interactionRepository;
    private final Clock clock;

    public AiExportService(InteractionRepository interactionRepository, Clock clock) {
        this.interactionRepository = interactionRepository;
        this.clock = clock;
    }

    /**
     * Du premier echange de chaque senior jusqu'a hier. Les jours sans echange valent 0,
     * sinon MS7 ne verrait pas une baisse des contacts. Aujourd'hui est exclu : jour incomplet.
     */
    @Transactional(readOnly = true)
    public List<AiExportRow> socialInteractions() {
        LocalDate today = LocalDate.now(clock);
        Map<String, TreeMap<LocalDate, Integer>> perSenior = new LinkedHashMap<>();
        for (Object[] row : interactionRepository.findRealExchangesBefore(today.atStartOfDay())) {
            perSenior.computeIfAbsent((String) row[0], k -> new TreeMap<>())
                    .merge(((LocalDateTime) row[1]).toLocalDate(), 1, Integer::sum);
        }

        List<AiExportRow> export = new ArrayList<>();
        perSenior.forEach((senior, days) -> {
            for (LocalDate day = days.firstKey(); day.isBefore(today); day = day.plusDays(1)) {
                export.add(new AiExportRow(senior, day.atStartOfDay(), "social_interactions",
                        days.getOrDefault(day, 0), "count"));
            }
        });
        return export;
    }
}
