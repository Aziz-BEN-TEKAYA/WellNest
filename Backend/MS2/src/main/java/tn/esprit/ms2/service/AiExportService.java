package tn.esprit.ms2.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms2.dto.ExportRecord;
import tn.esprit.ms2.entity.DailyActivitySummary;
import tn.esprit.ms2.repository.DailyActivitySummaryRepository;

import java.util.List;
import java.util.stream.Stream;

/** Donnees lues chaque nuit par l'AI Engine : pas, minutes actives et minutes assises de chaque jour. */
@Service
@RequiredArgsConstructor
public class AiExportService {

    private final DailyActivitySummaryRepository summaryRepository;

    @Transactional(readOnly = true)
    public List<ExportRecord> exportForAi() {
        return summaryRepository.findAll().stream().flatMap(AiExportService::records).toList();
    }

    /** Un champ non saisi vaut 0 dans le resume : il n'est pas exporte (pas de donnee n'est pas pas d'activite). */
    private static Stream<ExportRecord> records(DailyActivitySummary day) {
        return Stream.of(
                        record(day, "daily_steps", day.getSteps(), "steps"),
                        record(day, "daily_active_minutes", day.getActiveMinutes(), "min"),
                        record(day, "daily_sedentary_minutes", day.getSedentaryMinutes(), "min"))
                .filter(r -> r.value() > 0);
    }

    private static ExportRecord record(DailyActivitySummary day, String metric, double value, String unit) {
        return new ExportRecord(day.getUserId(), day.getDate().atStartOfDay(), metric, value, unit,
                day.getSource().name(), "COMPLETE");
    }
}
