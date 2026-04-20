package com.app.nurseryServer.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentOrderResponse(
        String paymentOrderId,
        String razorpayOrderId,
        String receipt,
        BigDecimal amount,
        String currency,
        PaymentStatus status,
        String razorpayPaymentId,
        String razorpaySignature,
        String username,
        String email,
        String mobileNumber,
        String orderId,
        LocalDateTime createdAt
) {
}
