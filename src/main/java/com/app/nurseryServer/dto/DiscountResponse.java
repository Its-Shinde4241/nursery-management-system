package com.app.nurseryServer.dto;

import java.time.LocalDate;

public record DiscountResponse(
        String discountId,
        String code,
        Double discountPercentage,
        LocalDate expiryDate,
        Boolean isActive
) {
}
