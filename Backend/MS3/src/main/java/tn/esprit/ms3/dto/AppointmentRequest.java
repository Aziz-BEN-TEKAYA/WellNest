package tn.esprit.ms3.dto;

import jakarta.validation.constraints.NotNull;
import tn.esprit.ms3.profile.Appointment;

import java.time.LocalDateTime;

public record AppointmentRequest(@NotNull LocalDateTime dateTime, String doctorName, String reason) {

    public Appointment toEntity() {
        Appointment a = new Appointment();
        a.setDateTime(dateTime);
        a.setDoctorName(doctorName);
        a.setReason(reason);
        return a;          // reminderSent garde sa valeur par defaut (false)
    }
}