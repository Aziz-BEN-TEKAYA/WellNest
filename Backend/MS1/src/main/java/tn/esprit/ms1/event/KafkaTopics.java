package tn.esprit.ms1.event;

/** Topics ecoutes par MS1 (convention : wellnest.<domaine>.<evenement-au-passe>). */
public final class KafkaTopics {

    private KafkaTopics() { }

    /** Publie par MS2 (Physical Activity) quand une seance est enregistree. */
    public static final String ACTIVITY_SESSION_COMPLETED = "wellnest.activity.session-completed";

    /** Un groupe par microservice : MS1 recoit sa propre copie de chaque message. */
    public static final String CONSUMER_GROUP = "nutrition";
}
