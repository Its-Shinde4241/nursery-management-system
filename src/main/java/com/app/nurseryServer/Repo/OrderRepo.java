package com.app.nurseryServer.Repo;

import com.app.nurseryServer.dto.OrderStatus;
import com.app.nurseryServer.model.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrderRepo extends JpaRepository<Order, UUID> {
    Optional<Order> findByOrderId(String orderId);

    @EntityGraph(attributePaths = {"user", "items", "items.product", "paymentOrder"})
    @Query("SELECT DISTINCT o FROM Order o WHERE o.orderId = :orderId")
    Optional<Order> findDetailedByOrderId(@Param("orderId") String orderId);
    
    @Query("SELECT o FROM Order o WHERE o.user.userId = :userId")
    Page<Order> findByUserId(@Param("userId") String userId, Pageable pageable);
    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    boolean existsOrderByOrderId(String orderId);

    void deleteOrderByOrderId(String orderId);
}
