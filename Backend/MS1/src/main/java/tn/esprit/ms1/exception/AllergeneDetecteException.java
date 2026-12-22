package tn.esprit.ms1.exception;

/** Repas refuse : il contient un allergene declare dans le profil sante (MS3). Repond 422. */
public class AllergeneDetecteException extends BusinessRuleException {
    public AllergeneDetecteException(String allergie) {
        super("Ce repas contient " + allergie + " : allergie declaree dans le profil sante");
    }
}
