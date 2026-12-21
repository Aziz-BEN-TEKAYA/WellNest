package tn.esprit.ms5.exception;

/** Donnees incoherentes detectees par une regle metier (date dans le passe, periode inversee...). -> 400 */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}