package com.app.nurseryServer.dto;

import jakarta.validation.constraints.NotBlank;

public record RegisterRequest(
        @NotBlank(message = "name is required")
        String name,
        @NotBlank(message = "password is required")
        String password,
        @NotBlank(message = "email is required")
        String email,
        @NotBlank(message = "address is required")
        String address,
        @NotBlank(message = "mobile number is required")
        String phoneNumber
) {
}
