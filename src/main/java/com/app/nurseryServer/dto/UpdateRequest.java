package com.app.nurseryServer.dto;

import jakarta.validation.constraints.Pattern;
import java.util.Date;

public record UpdateRequest(
        String name,
        
        String password,
        
        @Pattern(regexp = "^[0-9]{10}$", message = "Phone number must be 10 digits")
        String phoneNumber,
        
        String address,
        
        Date dob,
        
        String gender
) {
}
