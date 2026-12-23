package tn.esprit.ms6.enums;

/**
 * Cycle de vie d'une commande, livraison comprise.
 * PENDING -> PAID -> PREPARING -> SHIPPED -> DELIVERED
 * PENDING -> PAYMENT_FAILED
 * PENDING, PAID ou PREPARING -> CANCELLED (tant que la commande n'est pas expédiée)
 */
public enum OrderStatus {
    PENDING,
    PAYMENT_FAILED,
    PAID,
    PREPARING,
    SHIPPED,
    DELIVERED,
    CANCELLED
}