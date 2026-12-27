package tn.esprit.ms6.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import tn.esprit.ms6.entity.OrderItem;
import tn.esprit.ms6.enums.OrderStatus;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Pageable;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    List<OrderItem> findByOrderId(Long orderId);

    boolean existsByProductId(Long productId);

    /** Quantités vendues par produit, pour les commandes dont le statut est dans la liste. */
    @Query("""
            select oi.product.id as productId, sum(oi.quantity) as total
            from OrderItem oi
            where oi.order.status in :statuses
            group by oi.product.id
            """)
    List<ProductSales> findSoldQuantities(@Param("statuses") Collection<OrderStatus> statuses);

    interface ProductSales {
        Long getProductId();

        Long getTotal();
    }

    /** Produits les plus vendus (quantité et chiffre d'affaires), pour les commandes dont le statut est dans la liste. */
    @Query("""
            select oi.product.id as productId, oi.product.name as name,
                   sum(oi.quantity) as quantity, sum(oi.quantity * oi.unitPrice) as revenue
            from OrderItem oi
            where oi.order.status in :statuses
            group by oi.product.id, oi.product.name
            order by sum(oi.quantity) desc
            """)
    List<ProductRanking> findTopProducts(@Param("statuses") Collection<OrderStatus> statuses, Pageable pageable);

    /** Ventes par catégorie. */
    @Query("""
            select oi.product.category.id as categoryId, oi.product.category.name as categoryName,
                   sum(oi.quantity) as quantity, sum(oi.quantity * oi.unitPrice) as revenue
            from OrderItem oi
            where oi.order.status in :statuses
            group by oi.product.category.id, oi.product.category.name
            order by sum(oi.quantity * oi.unitPrice) desc
            """)
    List<CategorySales> findSalesByCategory(@Param("statuses") Collection<OrderStatus> statuses);

    interface ProductRanking {
        Long getProductId();

        String getName();

        Long getQuantity();

        java.math.BigDecimal getRevenue();
    }

    interface CategorySales {
        Long getCategoryId();

        String getCategoryName();

        Long getQuantity();

        java.math.BigDecimal getRevenue();
    }
}