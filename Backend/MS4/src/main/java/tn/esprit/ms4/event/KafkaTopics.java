package tn.esprit.ms4.event;

/**
 * Topics Kafka de Sleep & Mental Wellness.
 * Convention commune WellNest : wellnest.<domaine>.<evenement-au-passe>, cle = userId du senior.
 */
public final class KafkaTopics {

    /** A3 : une nuit difficile vient d'etre enregistree. Lu par MS2 (activite douce), MS5 (aidant) et MS7 (IA). */
    public static final String SLEEP_POOR_NIGHT_DETECTED = "wellnest.sleep.poor-night-detected";

    private KafkaTopics() {
    }
}
