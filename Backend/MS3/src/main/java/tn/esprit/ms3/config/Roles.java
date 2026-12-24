package tn.esprit.ms3.config;

/** Roles du realm Keycloak "wellnest" (memes noms dans tous les microservices). */
public final class Roles {

    /** Senior : ne voit et ne modifie que son propre profil de sante. */
    public static final String RETIREE = "RETIREE";
    /** Aidant : consulte le profil des seniors qu'il accompagne. */
    public static final String CAREGIVER = "CAREGIVER";
    /** Professionnel de sante qui suit le senior. */
    public static final String SPECIALIST = "SPECIALIST";
    /** Administrateur. */
    public static final String ADMIN = "ADMIN";
    /** Compte technique de l'AI Engine (jamais une personne) : lecture de /export/ai uniquement. */
    public static final String AI_ENGINE = "AI_ENGINE";

    private Roles() {
    }
}
