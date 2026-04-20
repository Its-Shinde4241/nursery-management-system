package com.app.nurseryServer.Repo;

import com.app.nurseryServer.model.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrderItemRepo extends JpaRepository<OrderItem, UUID> {
    Optional<OrderItem> findByOrderItemId(String orderItemId);
    List<OrderItem> findByOrderId(UUID orderId);
}
