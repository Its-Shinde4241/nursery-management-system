package com.app.nurseryServer.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;


public record OrderResponse(
        String orderId,
        String userId,
        String customerName,
        String customerEmail,
        String customerPhone,
        String paymentOrderId,
        String razorpayOrderId,
        String razorpayPaymentId,
        PaymentStatus paymentStatus,
        String paymentCurrency,
        LocalDateTime paymentCreatedAt,
        LocalDateTime paymentExpiresAt,
        List<OrderItemResponse> items,
        OrderStatus status,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal taxAmount,
        BigDecimal shippingCost,
        BigDecimal totalPrice,
        BigDecimal pricePaid,
        LocalDateTime bookingDate,
        String address,
        LocalDateTime deliveryDate,
        //   Cancellation tracking fields
        LocalDateTime cancelledAt,
        BigDecimal refundAmount,
        String cancellationReason,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
