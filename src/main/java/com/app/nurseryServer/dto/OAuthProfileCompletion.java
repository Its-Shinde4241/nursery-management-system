package com.app.nurseryServer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record OAuthProfileCompletion(
        @NotBlank(message = "phone number is required")
        @Pattern(regexp = "^[0-9]{10}$", message = "Phone number must be 10 digits")
        String phoneNumber,
        
        @NotBlank(message = "address is required")
        String address
) {
}
