package com.app.nurseryServer.Repo;

import com.app.nurseryServer.dto.OrderStatus;
import com.app.nurseryServer.model.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrderRepo extends JpaRepository<Order, UUID> {
    Optional<Order> findByOrderId(String orderId);
    
    @Query("SELECT o FROM Order o WHERE o.user.userId = :userId")
    List<Order> findByUserId(@Param("userId") String userId);
    List<Order> findByStatus(OrderStatus status);

    boolean existsOrderByOrderId(String orderId);

    void deleteOrderByOrderId(String orderId);
}
