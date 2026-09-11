package com.app.nurseryServer.dto;

import java.math.BigDecimal;

public record OrderItemResponse(
        String orderItemId,
        String productId,
        String productName,
        BigDecimal price,
        Integer quantity,
        BigDecimal taxRate,
        BigDecimal cgstAmount,
        BigDecimal sgstAmount,
        BigDecimal igstAmount,
        BigDecimal taxAmount,
        String taxType
) {
}
