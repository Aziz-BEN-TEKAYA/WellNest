package tn.esprit.ms5.entity;

import java.time.Instant;

import org.springframework.data.domain.Persistable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

/**
 * Evenement Kafka deja traite. eventId est la cle primaire : la base refuse donc deux lignes
 * pour le meme evenement, meme si deux traitements s'executent en meme temps.
 *
 * Persistable : sans cela, Spring Data ferait un "merge" (lecture puis mise a jour) parce que
 * l'identifiant est deja rempli. Ici on veut toujours un INSERT.
 */
@Entity
@Table(name = "processed_event")
public class ProcessedEvent implements Persistable<String> {

    @Id
    @Column(name = "event_id", nullable = false, length = 100, updatable = false)
    private String eventId;

    @Column(name = "topic", nullable = false, length = 200, updatable = false)
    private String topic;

    @Column(name = "processed_at", nullable = false, updatable = false)
    private Instant processedAt;

    @Transient
    private boolean newEntity = true;

    protected ProcessedEvent() {
        // requis par JPA
    }

    public ProcessedEvent(String eventId, String topic, Instant processedAt) {
        this.eventId = eventId;
        this.topic = topic;
        this.processedAt = processedAt;
    }

    @Override
    public String getId() { return eventId; }

    @Override
    public boolean isNew() { return newEntity; }

    @PostLoad
    @PostPersist
    void markStored() {
        this.newEntity = false;
    }

    public String getTopic() { return topic; }

    public Instant getProcessedAt() { return processedAt; }
}
