package com.app.nurseryServer.model;

import com.app.nurseryServer.dto.OrderStatus;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "orders")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Order {

    @Id
    @GeneratedValue
    private UUID id;

    // surrogate key for business logic
    @Column(nullable = false, unique = true, updatable = false)
    private String orderId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference
    private List<OrderItem> items;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Column(nullable = false)
    private BigDecimal subtotal;  // Sum of items before discounts/taxes
    
    @Column(nullable = false)
    private BigDecimal discountAmount = BigDecimal.ZERO;
    
    @Column(nullable = false)
    private BigDecimal taxAmount;
    
    @Column(nullable = false)
    private BigDecimal shippingCost;

    @Column(nullable = false)
    private BigDecimal totalPrice;  // Final total: subtotal - discount + tax + shipping

    @Column(nullable = true)
    private BigDecimal pricePaid;

    @Column(name = "booking_date", nullable = false)
    private LocalDateTime bookingDate;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String address;

    @Column(name = "delivery_date", nullable = true)
    private LocalDateTime deliveryDate;

    // ✅ Cancellation tracking for real-world auditing
    @Column(name = "cancelled_at", nullable = true)
    private LocalDateTime cancelledAt;

    @Column(name = "refund_amount", nullable = true)
    private BigDecimal refundAmount;

    @Column(name = "cancellation_reason", nullable = true, length = 500)
    private String cancellationReason;

    @PrePersist
    public void generateOrderId() {
        if (this.orderId == null) {
            this.orderId = UUID.randomUUID().toString();
        }
    }

    public Order(UUID id) {
        this.id = id;
    }
}
