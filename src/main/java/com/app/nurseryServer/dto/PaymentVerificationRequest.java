package com.app.nurseryServer.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request sent by frontend after successful Razorpay payment
 * Contains only the proof returned by Razorpay Checkout. The order is created
 * from the immutable snapshot saved during payment initiation.
 */
public record PaymentVerificationRequest(
        @NotBlank(message = "Razorpay order ID is required")
        String razorpayOrderId,     // From Razorpay success response
        @NotBlank(message = "Razorpay payment ID is required")
        String razorpayPaymentId,   // From Razorpay success response
        @NotBlank(message = "Razorpay signature is required")
        String razorpaySignature    // From Razorpay - for verification (CRITICAL)
) {}
