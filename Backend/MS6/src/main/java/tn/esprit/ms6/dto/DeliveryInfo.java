package tn.esprit.ms6.dto;

import java.time.LocalDateTime;

public record DeliveryInfo(
        String address,
        String trackingNumber,
        LocalDateTime estimatedDeliveryDate,
        LocalDateTime preparationDate,
        LocalDateTime shippingDate,
        LocalDateTime deliveryDate
) {
}