package com.app.nurseryServer.dto;

import jakarta.validation.constraints.*;
import java.util.UUID;

public record ReviewCreateRequest(
        @NotBlank(message = "Product ID is required")
        String productId,
        
        @NotNull(message = "Rating is required")
        @Min(value = 1, message = "Rating must be between 1 and 5")
        @Max(value = 5, message = "Rating must be between 1 and 5")
        Integer rating,
        
        @Size(max = 1000, message = "Comment cannot exceed 1000 characters")
        String comment
) {
}
