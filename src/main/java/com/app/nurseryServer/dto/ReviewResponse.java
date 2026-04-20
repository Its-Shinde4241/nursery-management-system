package com.app.nurseryServer.dto;

import java.time.LocalDateTime;

public record ReviewResponse(
        String reviewId,
        String userId,
        String productId,
        Integer rating,
        String comment,
        LocalDateTime createdAt
) {
}
