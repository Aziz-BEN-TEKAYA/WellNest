package tn.esprit.ms1.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

import java.time.LocalDateTime;

/** Evenement Kafka deja traite (eventId) : un message recu deux fois n'est applique qu'une fois. */
@Entity
public class EvenementTraite {

    @Id
    private String eventId;

    private LocalDateTime traiteLe = LocalDateTime.now();

    protected EvenementTraite() { }

    public EvenementTraite(String eventId) { this.eventId = eventId; }

    public String getEventId() { return eventId; }
    public LocalDateTime getTraiteLe() { return traiteLe; }
}
