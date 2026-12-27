package tn.esprit.ms6.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.ms6.dto.ExportRecord;
import tn.esprit.ms6.entity.Order;
import tn.esprit.ms6.enums.OrderStatus;
import tn.esprit.ms6.repository.OrderRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Données lues par MS7 : par retraité et par jour, nombre de commandes et montant dépensé. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AiExportService {

    /** Commandes réellement passées. */
    private static final Set<OrderStatus> COUNTED =
            Set.of(OrderStatus.PAID, OrderStatus.PREPARING, OrderStatus.SHIPPED, OrderStatus.DELIVERED);

    private final OrderRepository orderRepository;

    public List<ExportRecord> exportForAi() {
        record Key(String userId, LocalDate day) { }

        Map<Key, List<Order>> byDay = orderRepository.findAll().stream()
                .filter(o -> COUNTED.contains(o.getStatus()) && o.getOrderDate() != null)
                .collect(Collectors.groupingBy(o -> new Key(retiree(o), o.getOrderDate().toLocalDate())));

        return byDay.entrySet().stream().flatMap(e -> {
            String user = e.getKey().userId();
            LocalDate day = e.getKey().day();
            BigDecimal spent = e.getValue().stream()
                    .map(Order::getTotalAmount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return List.of(
                    line(user, day, "store_orders", e.getValue().size(), "commandes"),
                    line(user, day, "store_spent", spent.doubleValue(), "TND")).stream();
        }).toList();
    }

    /** Le bénéficiaire si un aidant a commandé pour lui, sinon l'acheteur. */
    private static String retiree(Order o) {
        return o.getBeneficiaryUserId() != null && !o.getBeneficiaryUserId().isBlank()
                ? o.getBeneficiaryUserId() : o.getBuyerUserId();
    }

    private static ExportRecord line(String userId, LocalDate day, String metric, double value, String unit) {
        return new ExportRecord(userId, day.atStartOfDay(), metric, value, unit, "STORE", "COMPLETE");
    }
}