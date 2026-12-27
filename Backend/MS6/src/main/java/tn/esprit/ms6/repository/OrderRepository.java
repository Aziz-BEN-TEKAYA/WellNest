package tn.esprit.ms6.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.ms6.entity.Order;

import java.util.List;
import java.util.Optional;

import java.math.BigDecimal;
import java.util.Collection;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.ms6.enums.OrderStatus;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByBuyerUserId(String buyerUserId);

    List<Order> findByBeneficiaryUserId(String beneficiaryUserId);
    Optional<Order> findByTrackingNumber(String trackingNumber);

    /** Nombre de commandes par statut. */
    @Query("select o.status as status, count(o) as total from tn.esprit.ms6.entity.Order o group by o.status")
    List<StatusCount> countByStatus();

    /** Chiffre d'affaires : somme des montants des commandes dont le statut est dans la liste. */
    @Query("select coalesce(sum(o.totalAmount), 0) from tn.esprit.ms6.entity.Order o where o.status in :statuses")
    BigDecimal sumRevenue(@Param("statuses") Collection<OrderStatus> statuses);

    interface StatusCount {
        OrderStatus getStatus();

        Long getTotal();
    }
}
