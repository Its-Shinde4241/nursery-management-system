package com.app.nurseryServer.dto;

import jakarta.validation.constraints.*;

public record OrderItemRequest(
        @NotBlank(message = "Product ID is required")
        String productId,
        
        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        Integer quantity
) {
}
