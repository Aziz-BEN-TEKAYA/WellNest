package tn.esprit.ms6;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import tn.esprit.ms6.dto.ExportRecord;
import tn.esprit.ms6.entity.Order;
import tn.esprit.ms6.enums.OrderStatus;
import tn.esprit.ms6.repository.OrderRepository;
import tn.esprit.ms6.service.AiExportService;

class AiExportServiceTests {

    @Test
    void seulesLesCommandesPayeesSontComptees() {
        OrderRepository repository = mock(OrderRepository.class);
        List<Order> orders = List.of(
                order(OrderStatus.PAID, "89.90"),
                order(OrderStatus.PAYMENT_FAILED, "50.00"));
        when(repository.findAll()).thenReturn(orders);

        Map<String, Double> values = new AiExportService(repository).exportForAi().stream()
                .collect(Collectors.toMap(ExportRecord::metric, ExportRecord::value));

        assertEquals(1.0, values.get("store_orders"));
        assertEquals(89.9, values.get("store_spent"));
    }

    private Order order(OrderStatus status, String amount) {
        Order order = mock(Order.class);
        when(order.getStatus()).thenReturn(status);
        when(order.getOrderDate()).thenReturn(LocalDateTime.of(2026, 12, 26, 10, 0));
        when(order.getTotalAmount()).thenReturn(new BigDecimal(amount));
        when(order.getBuyerUserId()).thenReturn("senior-1");
        return order;
    }
}