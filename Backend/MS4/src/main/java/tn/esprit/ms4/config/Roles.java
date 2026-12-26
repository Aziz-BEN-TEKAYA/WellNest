package tn.esprit.ms4.config;

/** Roles du realm Keycloak "wellnest" (memes noms dans tous les microservices). */
public final class Roles {

    /** Senior : ne voit et ne modifie que ses propres donnees. */
    public static final String RETIREE = "RETIREE";
    /** Aidant : consulte les donnees des seniors qu'il accompagne. */
    public static final String CAREGIVER = "CAREGIVER";
    /** Professionnel de sante qui suit le senior. */
    public static final String SPECIALIST = "SPECIALIST";
    /** Administrateur. */
    public static final String ADMIN = "ADMIN";

    private Roles() {
    }
}
