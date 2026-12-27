package tn.esprit.ms5.event;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Contrat A4, publie par MS6. userId = senior beneficiaire. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderPlacedEvent(
        String eventId,
        String userId,
        Long orderId,
        List<Item> items
) {

    public record Item(String name, boolean installationRequired) {
    }
}
