package com.app.nurseryServer.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;

import java.util.List;

/**
 * Request to initiate Razorpay payment (INDUSTRY STANDARD: Post-Payment Order Creation)
 * Frontend sends cart items + address for payment calculation
 * Order is created AFTER payment succeeds, not before
 */
public record PaymentInitiateRequest(
        @NotEmpty(message = "At least one item is required")
        List<@Valid OrderItemRequest> items,
        @NotBlank(message = "Address is required")
        @Pattern(regexp = ".{10,}", message = "Address must be at least 10 characters")
        String address,
        String discountCode              // Optional discount code
) {}
