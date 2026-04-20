package com.app.nurseryServer.dto;

import jakarta.validation.constraints.*;
import java.util.List;

public record OrderCreateRequest(
        @NotEmpty(message = "Order items are required")
        List<OrderItemRequest> items,
        
        @NotBlank(message = "Delivery address is required")
        String address,
        
        String discountCode  // Optional promotional/discount code
) {
}
