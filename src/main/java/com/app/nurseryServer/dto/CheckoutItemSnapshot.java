package com.app.nurseryServer.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Immutable item data captured before payment is initiated. Prices are never
 * read from the browser after checkout begins.
 */
public record CheckoutItemSnapshot(
        UUID productDatabaseId,
        String productId,
        String productName,
        BigDecimal unitPrice,
        BigDecimal taxRate,
        Integer quantity
) {
}
