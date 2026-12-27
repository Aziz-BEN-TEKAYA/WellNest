package tn.esprit.ms4.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms4.dto.ExportRecord;
import tn.esprit.ms4.entity.MoodEntry;
import tn.esprit.ms4.entity.StressEntry;
import tn.esprit.ms4.repository.MoodEntryRepository;
import tn.esprit.ms4.repository.SleepRecordRepository;
import tn.esprit.ms4.repository.StressEntryRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Donnees lues par l'AI Engine (MS7) : une valeur par retraite, par jour et par metrique.
 * Les notes et descriptions personnelles ne sont jamais envoyees.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiExportService {

    private final SleepRecordRepository sleepRecords;
    private final MoodEntryRepository moodEntries;
    private final StressEntryRepository stressEntries;

    public List<ExportRecord> exportForAi() {
        Stream<ExportRecord> nights = sleepRecords.findAll().stream()
                .filter(n -> n.getDurationMinutes() != null)
                .map(n -> line(n.getUserId(), n.getSleepDate(), "sleep_minutes", n.getDurationMinutes(), "min"));
        Stream<ExportRecord> moods = dailyMeans(moodEntries.findAll(), MoodEntry::getUserId,
                m -> m.getRecordedAt().toLocalDate(),
                m -> m.getMoodScore() != null ? m.getMoodScore() : m.getMoodLevel().getScore(), "mood_score");
        Stream<ExportRecord> stress = dailyMeans(stressEntries.findAll(), StressEntry::getUserId,
                s -> s.getRecordedAt().toLocalDate(), StressEntry::getStressLevel, "stress_level");
        return Stream.of(nights, moods, stress).flatMap(Function.identity()).toList();
    }

    /** Plusieurs saisies le meme jour (matin et soir) : MS7 recoit leur moyenne. */
    private static <T> Stream<ExportRecord> dailyMeans(List<T> entries, Function<T, String> user,
                                                       Function<T, LocalDate> day, ToDoubleFunction<T> value,
                                                       String metric) {
        record Key(String userId, LocalDate day) {
        }
        Map<Key, Double> means = entries.stream().collect(Collectors.groupingBy(
                e -> new Key(user.apply(e), day.apply(e)), Collectors.averagingDouble(value)));
        return means.entrySet().stream()
                .map(e -> line(e.getKey().userId(), e.getKey().day(), metric, e.getValue(), "score"));
    }

    private static ExportRecord line(String userId, LocalDate day, String metric, double value, String unit) {
        return new ExportRecord(userId, day.atStartOfDay(), metric, value, unit, "MANUAL", "COMPLETE");
    }
}
