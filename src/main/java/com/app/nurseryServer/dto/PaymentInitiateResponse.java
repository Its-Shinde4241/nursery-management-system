package com.app.nurseryServer.dto;

import java.math.BigDecimal;

/**
 * Response sent to frontend after payment initiation
 * Frontend uses this to open Razorpay modal
 */
public record PaymentInitiateResponse(
        String razorpayOrderId,      // Razorpay Order ID - critical for payment
        String razorpayKeyId,        // Public key - for frontend
        BigDecimal amount,           // Amount in rupees
        String currency,             // Currency (INR)
        String receipt,              // Receipt ID (payment order ID)
        String customerName,         // For Razorpay
        String customerEmail,        // For Razorpay
        String customerPhone         // For Razorpay
) {}
