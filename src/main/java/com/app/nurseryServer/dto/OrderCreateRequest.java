package com.app.nurseryServer.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record OrderCreateRequest(
        @NotEmpty(message = "Order items are required")
        List<OrderItemRequest> items,
        
        @NotNull(message = "Shipping address is required")
        @Valid
        DeliveryAddress shippingAddress,
        
        String discountCode
) {
}
