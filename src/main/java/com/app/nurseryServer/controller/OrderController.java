package com.app.nurseryServer.controller;

import com.app.nurseryServer.Service.OrderService;
import com.app.nurseryServer.Service.PaymentOrderService;
import com.app.nurseryServer.dto.*;
import com.app.nurseryServer.model.Order;
import com.app.nurseryServer.model.MyUserDetails;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final PaymentOrderService paymentOrderService;

    public OrderController(OrderService orderService, PaymentOrderService paymentOrderService) {
        this.orderService = orderService;
        this.paymentOrderService = paymentOrderService;
    }

    // orders created after payment succeeds

    @GetMapping("/{orderId}")
    public ResponseEntity<?> getOrderByOrderId(
            @PathVariable String orderId,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            Order order = orderService.getOrderByOrderId(orderId);
            // Verify user owns this order (unless they're admin)
            if (!order.getUser().getUserId().equals(userDetails.getUser().getUserId()) &&
                    userDetails.getUser().getRoles().stream()
                            .noneMatch(role -> role.toString().contains("ADMIN"))) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "You do not have access to this order"));
            }
            return ResponseEntity.ok(orderService.toOrderResponse(order));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping
    public ResponseEntity<?> getUserOrders(@AuthenticationPrincipal MyUserDetails userDetails, Pageable pageable) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            Page<Order> orders = orderService.getUserOrders(userDetails.getUser().getUserId(), pageable);
            return ResponseEntity.ok(orders.map(orderService::toOrderResponse));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/status/{status}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<?> getOrdersByStatus(@PathVariable String status, Pageable pageable) {
        try {
            OrderStatus orderStatus = OrderStatus.valueOf(status.toUpperCase());
            Page<Order> orders = orderService.getOrdersByStatus(orderStatus, pageable);
            return ResponseEntity.ok(orders.map(orderService::toOrderResponse));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/all")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<?> getAllOrders(Pageable pageable) {
        try {
            Page<Order> orders = orderService.getAllOrders(pageable);
            return ResponseEntity.ok(orders.map(orderService::toOrderResponse));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/{orderId}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ResponseEntity<?> updateOrderStatus(
            @PathVariable String orderId,
            @Valid @RequestBody OrderStatusUpdateRequest request) {
        try {
            String statusStr = request.status();
            if (statusStr == null || statusStr.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Status is required"));
            }
            OrderStatus status = OrderStatus.valueOf(statusStr.toUpperCase());
            Order updatedOrder = orderService.updateOrderStatus(orderId, status);
            return ResponseEntity.ok(orderService.toOrderResponse(updatedOrder));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid order status"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    @DeleteMapping("/{orderId}")
    public ResponseEntity<?> deleteOrder(@PathVariable String orderId) {
        try {
            orderService.deleteOrder(orderId);
            return ResponseEntity.ok(Map.of("message", "Order deleted successfully"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/{orderId}/cancel")
    public ResponseEntity<?> cancelOrder(
            @PathVariable String orderId,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            Order cancelledOrder = orderService.cancelOrder(orderId, userDetails.getUser().getUserId());
            // Process refunds in payment service (breaks circular dependency)
            paymentOrderService.refundPaymentsForOrder(cancelledOrder.getId());
            return ResponseEntity.ok(Map.of(
                    "message", "Order cancelled successfully",
                    "order", orderService.toOrderResponse(cancelledOrder)
            ));
        } catch (RuntimeException e) {
            if (e.getMessage().contains("Unauthorized")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", e.getMessage()));
            }
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }
}