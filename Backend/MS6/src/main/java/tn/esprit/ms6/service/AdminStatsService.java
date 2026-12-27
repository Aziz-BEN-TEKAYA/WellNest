package tn.esprit.ms6.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import tn.esprit.ms6.dto.AdminStatsResponse;
import tn.esprit.ms6.dto.AdminStatsResponse.CategorySales;
import tn.esprit.ms6.dto.AdminStatsResponse.LowStockProduct;
import tn.esprit.ms6.dto.AdminStatsResponse.StatusCount;
import tn.esprit.ms6.dto.AdminStatsResponse.TopProduct;
import tn.esprit.ms6.enums.OrderStatus;
import tn.esprit.ms6.exception.BadRequestException;
import tn.esprit.ms6.repository.OrderItemRepository;
import tn.esprit.ms6.repository.OrderRepository;
import tn.esprit.ms6.repository.ProductRepository;

/**
 * Statistiques pour l'administrateur : tout est calculé à partir des commandes, lignes et produits existants.
 * Une commande « vendue » est une commande payée (payée, en préparation, expédiée ou livrée).
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminStatsService {

    static final int DEFAULT_LOW_STOCK_THRESHOLD = 3;
    private static final int TOP_PRODUCTS_LIMIT = 5;
    private static final List<OrderStatus> SOLD_STATUSES = List.of(
            OrderStatus.PAID, OrderStatus.PREPARING, OrderStatus.SHIPPED, OrderStatus.DELIVERED);

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;

    public AdminStatsResponse compute(Integer lowStockThreshold) {
        int threshold = lowStockThreshold == null ? DEFAULT_LOW_STOCK_THRESHOLD : lowStockThreshold;
        if (threshold < 0) {
            throw new BadRequestException("Le seuil de stock faible ne peut pas être négatif");
        }

        // Nombre de commandes par statut : tous les statuts sont listés, même à 0
        Map<OrderStatus, Long> counts = orderRepository.countByStatus().stream()
                .collect(Collectors.toMap(c -> c.getStatus(), c -> c.getTotal()));
        List<StatusCount> byStatus = List.of(OrderStatus.values()).stream()
                .map(status -> new StatusCount(status, counts.getOrDefault(status, 0L)))
                .toList();
        long paidOrders = SOLD_STATUSES.stream().mapToLong(s -> counts.getOrDefault(s, 0L)).sum();

        BigDecimal revenue = orderRepository.sumRevenue(SOLD_STATUSES);

        List<LowStockProduct> lowStock = productRepository
                .findByStockLessThanEqualOrderByStockAscNameAsc(threshold).stream()
                .map(p -> new LowStockProduct(p.getId(), p.getName(), p.getStock()))
                .toList();

        List<TopProduct> top = orderItemRepository
                .findTopProducts(SOLD_STATUSES, PageRequest.of(0, TOP_PRODUCTS_LIMIT)).stream()
                .map(r -> new TopProduct(r.getProductId(), r.getName(), r.getQuantity(), r.getRevenue()))
                .toList();

        List<CategorySales> byCategory = orderItemRepository.findSalesByCategory(SOLD_STATUSES).stream()
                .map(r -> new CategorySales(r.getCategoryId(), r.getCategoryName(), r.getQuantity(), r.getRevenue()))
                .toList();

        return new AdminStatsResponse(revenue, paidOrders, byStatus, threshold, lowStock, top, byCategory);
    }
}