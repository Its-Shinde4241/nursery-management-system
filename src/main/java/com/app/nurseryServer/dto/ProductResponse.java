package com.app.nurseryServer.dto;

import java.math.BigDecimal;
import java.util.List;

public record ProductResponse(
        String productId,
        String name,
        String description,
        BigDecimal price,
        BigDecimal taxRate,
        String taxCategory,
        Integer stockQuantity,
        String categoryId,
        List<ProductImageResponse> images,
        ProductStatus status
) {
}
