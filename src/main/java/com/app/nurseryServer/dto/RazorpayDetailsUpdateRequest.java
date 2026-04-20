package com.app.nurseryServer.dto;

import jakarta.validation.constraints.NotBlank;

public record RazorpayDetailsUpdateRequest(
        @NotBlank(message = "Razorpay Payment ID is required")
        String razorpayPaymentId,
        
        @NotBlank(message = "Razorpay Signature is required")
        String razorpaySignature
) {
}
