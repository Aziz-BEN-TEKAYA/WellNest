package tn.esprit.ms6.dto;

import java.math.BigDecimal;
import java.util.List;

import tn.esprit.ms6.enums.OrderStatus;

/** Statistiques de la boutique pour l'administrateur (lecture seule). */
public record AdminStatsResponse(
        BigDecimal revenue,
        long paidOrders,
        List<StatusCount> ordersByStatus,
        int lowStockThreshold,
        List<LowStockProduct> lowStockProducts,
        List<TopProduct> topProducts,
        List<CategorySales> salesByCategory
) {

    public record StatusCount(OrderStatus status, long count) {
    }

    public record LowStockProduct(Long productId, String name, Integer stock) {
    }

    public record TopProduct(Long productId, String name, long quantity, BigDecimal revenue) {
    }

    public record CategorySales(Long categoryId, String categoryName, long quantity, BigDecimal revenue) {
    }
}