package com.app.nurseryServer.dto;

import java.util.List;

/**
 * Request sent by frontend after successful Razorpay payment
 * Contains payment proof + cart items for order creation (Industry Standard)
 * Items must be resent to ensure they haven't changed since payment initiation
 */
public record PaymentVerificationRequest(
        String razorpayOrderId,     // From Razorpay success response
        String razorpayPaymentId,   // From Razorpay success response
        String razorpaySignature,   // From Razorpay - for verification (CRITICAL)
        List<OrderItemRequest> items,  // Cart items to create order
        String address,             // Delivery address
        String discountCode         // Optional discount code
) {}
