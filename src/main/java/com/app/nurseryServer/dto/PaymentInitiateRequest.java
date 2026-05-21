package com.app.nurseryServer.dto;

import java.util.List;

/**
 * Request to initiate Razorpay payment (INDUSTRY STANDARD: Post-Payment Order Creation)
 * Frontend sends cart items + address for payment calculation
 * Order is created AFTER payment succeeds, not before
 */
public record PaymentInitiateRequest(
        List<OrderItemRequest> items,   // Cart items to purchase
        String address,                  // Delivery address
        String email,                    // Customer email
        String phoneNumber,              // Customer phone
        String discountCode              // Optional discount code
) {}
