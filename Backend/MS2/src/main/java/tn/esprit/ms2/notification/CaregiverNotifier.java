package tn.esprit.ms2.notification;

/** Canal d'envoi d'un message a l'aidant (journal aujourd'hui ; e-mail ou SMS plus tard). */
public interface CaregiverNotifier {

    void notify(String seniorId, String message);
}
