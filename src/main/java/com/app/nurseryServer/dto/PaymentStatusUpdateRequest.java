package com.app.nurseryServer.dto;

import jakarta.validation.constraints.NotBlank;

public record PaymentStatusUpdateRequest(
        @NotBlank(message = "Status is required")
        String status
) {
}
