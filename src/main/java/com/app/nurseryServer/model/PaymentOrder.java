package com.app.nurseryServer.model;

import com.app.nurseryServer.dto.PaymentStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "payment_orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentOrder {

    @Id
    @GeneratedValue
    private UUID id;

    // surrogate key for business logic
    @Column(nullable = false, unique = true, updatable = false)
    private String paymentOrderId;

    @Column(unique = true)
    private String razorpayOrderId;
    private String receipt;

    @Column(precision = 10, scale = 2)
    private BigDecimal amount;

    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    @Column(unique = true)
    private String razorpayPaymentId;
    private String razorpaySignature;
    private String username;
    private String email;
    private String mobileNumber;

    @Lob
    @Column(name = "checkout_snapshot", columnDefinition = "TEXT")
    private String checkoutSnapshot;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", unique = true)
    private Order order;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @Version
    private Long version;

    @PrePersist
    public void generatePaymentOrderId() {
        if (this.paymentOrderId == null) {
            this.paymentOrderId = UUID.randomUUID().toString();
        }
    }
}
