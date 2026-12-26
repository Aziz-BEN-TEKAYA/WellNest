package tn.esprit.ms6.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Événement A4 « commande confirmée » (paiement réussi), publié sur wellnest.store.order-placed.
 * userId = le bénéficiaire (le senior), c'est aussi la clé du message Kafka.
 * Aucune donnée de santé : seulement la commande.
 */
public record OrderPlacedEvent(
        String eventId,
        Instant occurredAt,
        String userId,
        Long orderId,
        String buyerUserId,
        String beneficiaryUserId,
        BigDecimal totalAmount,
        List<Item> items
) {

    public record Item(Long productId, String name, Integer quantity, boolean installationRequired) {
    }

    public static OrderPlacedEvent of(Long orderId, String buyerUserId, String beneficiaryUserId,
                                      BigDecimal totalAmount, List<Item> items) {
        return new OrderPlacedEvent(UUID.randomUUID().toString(), Instant.now(), beneficiaryUserId,
                orderId, buyerUserId, beneficiaryUserId, totalAmount, items);
    }
}