package com.app.nurseryServer.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Request to initiate Razorpay payment (INDUSTRY STANDARD: Post-Payment Order Creation)
 * Frontend sends cart items + address for payment calculation
 * Order is created AFTER payment succeeds, not before
 */
public record PaymentInitiateRequest(
        @NotEmpty(message = "At least one item is required")
        List<@Valid OrderItemRequest> items,
        @NotNull(message = "Shipping address is required")
        @Valid
        DeliveryAddress shippingAddress,
        String discountCode              // Optional discount code
) {}
