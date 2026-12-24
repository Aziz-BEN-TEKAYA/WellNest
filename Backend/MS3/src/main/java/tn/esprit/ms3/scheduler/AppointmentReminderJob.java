package tn.esprit.ms3.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms3.profile.Appointment;
import tn.esprit.ms3.profile.AppointmentRepository;

import java.time.LocalDate;
import java.util.List;

/**
 * Tache planifiee : chaque matin (wellnest.reminders.cron, 8 h par defaut), les rendez-vous
 * du lendemain recoivent leur rappel, une seule fois (reminderSent = true).
 * Le rappel est journalise ; la notification au senior et a ses proches reste a brancher (MS5).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AppointmentReminderJob {

    private final AppointmentRepository appointments;

    @Scheduled(cron = "${wellnest.reminders.cron:0 0 8 * * *}")
    @Transactional
    public void remindTomorrow() {
        remindFor(LocalDate.now().plusDays(1));
    }

    /** Envoie les rappels des rendez-vous du jour donne ; renvoie le nombre de rappels envoyes. */
    @Transactional
    public int remindFor(LocalDate day) {
        List<Appointment> due = appointments.dueForReminder(day.atStartOfDay(), day.plusDays(1).atStartOfDay());
        for (Appointment a : due) {
            log.info("Rappel RDV pour {} : {} le {} ({})", a.getProfile().getUserId(),
                    a.getDoctorName(), a.getDateTime(), a.getReason());
            a.setReminderSent(true);
        }
        return due.size();
    }
}
