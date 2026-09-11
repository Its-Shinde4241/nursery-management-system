package com.app.nurseryServer.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Server-calculated checkout state stored with a payment attempt.
 */
public record CheckoutSnapshot(
        List<CheckoutItemSnapshot> items,
        DeliveryAddress shippingAddress,
        String discountCode,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal taxAmount,
        BigDecimal shippingCost,
        BigDecimal totalPrice
) {
}
