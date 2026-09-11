package com.app.nurseryServer.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record ProductUpdateRequest(
        @Size(min = 3, max = 255, message = "Product name must be between 3 and 255 characters") String name,

        @Size(min = 10, message = "Description must be at least 10 characters") String description,

        @DecimalMin(value = "0.01", message = "Price must be greater than 0") BigDecimal price,

        @DecimalMin("0") @DecimalMax("100") BigDecimal taxRate,

        String taxCategory,

        @Min(value = 0, message = "Stock quantity cannot be negative") Integer stockQuantity,

        String categoryId,

        ProductStatus status) {
}
