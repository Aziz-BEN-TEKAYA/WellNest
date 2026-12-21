package tn.esprit.ms6.dto;

import tn.esprit.ms6.enums.OrderStatus;

import java.time.LocalDateTime;

public record TrackingResponse(
        String trackingNumber,
        OrderStatus status,
        LocalDateTime estimatedDeliveryDate,
        LocalDateTime preparationDate,
        LocalDateTime shippingDate,
        LocalDateTime deliveryDate
) {
}