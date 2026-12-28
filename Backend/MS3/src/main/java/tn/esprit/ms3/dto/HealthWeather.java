
package tn.esprit.ms3.dto;

public record HealthWeather(
        String weatherCode,
        String title,
        String message,
        long watchedCount,
        int periodDays,
        String nextAppointmentTitle,
        Long daysUntilAppointment
) {
}
