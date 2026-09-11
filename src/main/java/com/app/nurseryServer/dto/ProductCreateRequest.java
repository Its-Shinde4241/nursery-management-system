package com.app.nurseryServer.dto;

import jakarta.validation.constraints.*;
import org.springframework.web.multipart.MultipartFile;
import java.math.BigDecimal;

public record ProductCreateRequest(
        @NotBlank(message = "Product name is required")
        @Size(min = 3, max = 255, message = "Product name must be between 3 and 255 characters")
        String name,
        
        @NotBlank(message = "Product description is required")
        @Size(min = 10, message = "Description must be at least 10 characters")
        String description,
        
        @NotNull(message = "Product price is required")
        @DecimalMin(value = "0.01", message = "Price must be greater than 0")
        BigDecimal price,

        @NotNull @DecimalMin("0") @DecimalMax("100")
        BigDecimal taxRate,

        String taxCategory,
        
        @NotNull(message = "Stock quantity is required")
        @Min(value = 0, message = "Stock quantity cannot be negative")
        Integer stockQuantity,
        
        @NotBlank(message = "Category ID is required")
        String categoryId,
        
        @NotBlank(message = "Product status is required")
        String status,  // Form-data sends as String, we convert in controller
        
        @NotNull(message = "At least one product image is required")
        MultipartFile[] images
) {
}
