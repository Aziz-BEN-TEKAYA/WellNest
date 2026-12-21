package tn.esprit.ms2.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tn.esprit.ms2.event.MobilityAlertRaisedEvent;

/**
 * @Async : quand une alerte est enregistree (apres le commit), le message a l'aidant est prepare
 * et envoye dans un thread du pool "ms2-async-". La requete HTTP (ou la tache planifiee)
 * qui a cree l'alerte n'attend pas cet envoi.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MobilityAlertNotificationListener {

    private final CaregiverNotifier notifier;

    @Async
    @TransactionalEventListener
    public void on(MobilityAlertRaisedEvent event) {
        log.debug("Notification de l'alerte {} preparee dans le thread {}", event.alertId(),
                Thread.currentThread().getName());
        notifier.notify(event.userId(), message(event));
    }

    static String message(MobilityAlertRaisedEvent event) {
        String what = switch (event.alertType()) {
            case "STEP_DROP" -> "a beaucoup moins marche que d'habitude";
            case "SEDENTARY_INCREASE" -> "est reste(e) assis(e) bien plus longtemps que d'habitude";
            default -> "a ete moins actif(ve) que d'habitude";
        };
        return "Le " + event.detectedOn() + ", votre proche " + what + " (" + event.observedValue()
                + " contre " + event.baselineValue() + " en temps normal, soit " + event.deviationPercent()
                + " %). Un petit appel pour prendre de ses nouvelles ?";
    }
}
