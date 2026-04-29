package com.app.nurseryServer.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;


public record OrderResponse(
        String orderId,
        String userId,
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
        // ✅ Cancellation tracking fields
        LocalDateTime cancelledAt,
        BigDecimal refundAmount,
        String cancellationReason,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
