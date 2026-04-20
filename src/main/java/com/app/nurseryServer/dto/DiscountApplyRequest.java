package com.app.nurseryServer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record DiscountApplyRequest(
        @NotBlank(message = "Discount code is required")
        String code,
        
        @NotNull(message = "Price is required")
        BigDecimal price
) {
}
