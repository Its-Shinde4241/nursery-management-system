package com.app.nurseryServer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

/**
 * Structured delivery address captured at checkout and stored in the payment snapshot.
 */
public record DeliveryAddress(
        @NotBlank(message = "Recipient name is required")
        String fullName,
        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^[0-9+()\\- ]{7,20}$", message = "Phone number is invalid")
        String phone,
        @NotBlank(message = "Address line 1 is required")
        String addressLine1,
        String addressLine2,
        String landmark,
        @NotBlank(message = "City is required")
        String city,
        String district,
        @NotBlank(message = "State is required")
        String state,
        @NotBlank(message = "PIN code is required")
        @Pattern(regexp = "^[0-9]{6}$", message = "PIN code must contain 6 digits")
        String postalCode,
        String country,
        BigDecimal latitude,
        BigDecimal longitude,
        String deliveryInstructions
) {
    public String formatted() {
        return String.join(", ",
                fullName,
                phone,
                addressLine1,
                addressLine2 == null ? "" : addressLine2,
                landmark == null ? "" : landmark,
                city,
                district == null ? "" : district,
                state,
                postalCode,
                country == null || country.isBlank() ? "India" : country
        ).replaceAll(", ,", ",").replaceAll(", $", "");
    }
}
