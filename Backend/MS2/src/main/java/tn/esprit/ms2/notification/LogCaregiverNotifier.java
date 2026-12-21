package tn.esprit.ms2.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Notification simulee : ecrite dans le journal. L'aidant est aussi prevenu par Kafka
 * (Caregiver & Social ecoute wellnest.activity.mobility-alert-raised).
 */
@Slf4j
@Component
public class LogCaregiverNotifier implements CaregiverNotifier {

    @Override
    public void notify(String seniorId, String message) {
        log.info("[NOTIFICATION aidant du senior {}] {}", seniorId, message);
    }
}
