package com.app.nurseryServer.dto;

import java.time.LocalDateTime;
import java.util.List;

public record WishlistResponse(
        String wishlistId,
        String userId,
        List<String> productIds,
        LocalDateTime createdAt
) {
}
