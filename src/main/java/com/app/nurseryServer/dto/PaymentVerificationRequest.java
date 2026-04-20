package com.app.nurseryServer.dto;

/**
 * Request sent by frontend after successful Razorpay payment
 * Contains payment proof from Razorpay
 */
public record PaymentVerificationRequest(
        String razorpayOrderId,     // From Razorpay success response
        String razorpayPaymentId,   // From Razorpay success response
        String razorpaySignature    // From Razorpay - for verification (CRITICAL)
) {}
