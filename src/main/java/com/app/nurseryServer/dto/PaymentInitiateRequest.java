package com.app.nurseryServer.dto;

/**
 * Request to initiate Razorpay payment
 * Frontend sends this after customer clicks "Pay Now"
 */
public record PaymentInitiateRequest(
        String orderId,         // Order ID to pay for
        String email,           // Customer email
        String phoneNumber,     // Customer phone
        String address          // Delivery address
) {}
