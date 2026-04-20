package com.app.nurseryServer.dto;

import java.util.List;

public record CartResponse(
        String cartId,
        String userId,
        List<CartItemResponse> items
) {
}
