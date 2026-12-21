package tn.esprit.ms2.event;

/**
 * Noms des topics Kafka publies (et consommes) par Physical Activity & Mobility.
 * Convention commune WellNest : wellnest.<domaine>.<evenement-au-passe>.
 * Cle de chaque message = userId (tous les evenements d'un senior restent dans l'ordre).
 */
public final class KafkaTopics {

    /** Une seance d'activite vient d'etre enregistree. Consommateurs : Nutrition, Sommeil, AI Engine. */
    public static final String ACTIVITY_SESSION_COMPLETED = "wellnest.activity.session-completed";

    /** Une baisse de mobilite a ete detectee. Consommateurs : Accompagnement familial (aidant), AI Engine. */
    public static final String MOBILITY_ALERT_RAISED = "wellnest.activity.mobility-alert-raised";

    /** Un senior a donne son avis sur une seance. Consommateurs : Accompagnement familial (hub d'activites), AI Engine. */
    public static final String ACTIVITY_SESSION_REVIEWED = "wellnest.activity.session-reviewed";

    /** RECU de Sleep & Wellness (MS4) : nuit difficile -> activites douces le lendemain. */
    public static final String SLEEP_POOR_NIGHT_DETECTED = "wellnest.sleep.poor-night-detected";

    /** Groupe de consommateurs de Physical Activity (toutes ses instances se partagent les messages). */
    public static final String CONSUMER_GROUP = "physical-activity";

    private KafkaTopics() {
    }
}
