package tn.esprit.ms5.exception;

/** Ressource inexistante, ou appartenant a un autre retraite (meme reponse pour ne rien reveler). */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}