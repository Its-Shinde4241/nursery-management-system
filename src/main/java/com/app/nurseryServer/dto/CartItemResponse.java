package com.app.nurseryServer.dto;

public record CartItemResponse(
        String cartItemId,
        String productId,
        Integer quantity,
        String productName,
        java.math.BigDecimal price,
        java.math.BigDecimal taxRate
) {
}
