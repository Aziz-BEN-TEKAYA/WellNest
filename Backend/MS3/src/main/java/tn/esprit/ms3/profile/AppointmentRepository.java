package tn.esprit.ms3.profile;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    /** Rendez-vous dans l'intervalle [from, to[ dont le rappel n'a pas encore ete envoye. */
    @Query("""
            select a from Appointment a join fetch a.profile
            where a.reminderSent = false and a.dateTime >= :from and a.dateTime < :to
            order by a.dateTime
            """)
    List<Appointment> dueForReminder(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
