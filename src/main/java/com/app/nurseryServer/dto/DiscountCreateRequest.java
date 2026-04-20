package com.app.nurseryServer.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record DiscountCreateRequest(
        @NotBlank(message = "Discount code is required")
        @Size(min = 3, max = 50, message = "Discount code must be between 3 and 50 characters")
        String code,
        
        @NotNull(message = "Percentage is required")
        @Min(value = 1, message = "Percentage must be at least 1")
        @Max(value = 100, message = "Percentage cannot exceed 100")
        Double percentage,
        
        @NotNull(message = "Expiry date is required")
        @Future(message = "Expiry date must be in the future")
        LocalDate expiryDate
) {
}
