package tn.esprit.ms2.security;

/** Roles du realm Keycloak "wellnest" (memes noms dans tous les microservices). */
public final class Roles {

    /** Senior : ne voit et ne modifie que ses propres donnees. */
    public static final String RETIREE = "RETIREE";
    /** Aidant : consulte les donnees des seniors qu'il accompagne. */
    public static final String CAREGIVER = "CAREGIVER";
    /** Professionnel qui suit le senior (medecin, kine, coach APA...) : consignes professionnelles. */
    public static final String SPECIALIST = "SPECIALIST";
    /** Administrateur : referentiels (categories, types d'activite). */
    public static final String ADMIN = "ADMIN";

    private Roles() {
    }
}
