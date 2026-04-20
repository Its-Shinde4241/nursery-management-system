package com.app.nurseryServer.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record DiscountUpdateRequest(
        @NotNull(message = "Percentage is required")
        @Min(value = 1, message = "Percentage must be at least 1")
        @Max(value = 100, message = "Percentage cannot exceed 100")
        Double percentage,
        
        @NotNull(message = "Expiry date is required")
        LocalDate expiryDate,
        
        @NotNull(message = "Active status is required")
        Boolean isActive
) {
}
