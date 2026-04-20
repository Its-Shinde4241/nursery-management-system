package com.app.nurseryServer.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record PaymentOrderCreateRequest(
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
        BigDecimal amount,
        
        @NotBlank(message = "Currency is required")
        String currency,
        
        @NotBlank(message = "Username is required")
        String username,
        
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        String email,
        
        @NotBlank(message = "Mobile number is required")
        @Pattern(regexp = "^[0-9]{10}$|^[+]?[0-9]{1,3}[0-9]{10}$", message = "Mobile number must be valid")
        String mobileNumber,
        
        String receipt
) {
}
