package tn.esprit.ms5.exception;

/** Conflit avec l'etat actuel des donnees (e-mail deja utilise, contact desactive...). */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}