package com.app.nurseryServer.dto;

import java.time.LocalDateTime;

public record UserResponse(
        String userId,
        String name,
        String email,
        String profileImageUrl,
        String phoneNumber,
        String address,
        java.util.Date dob,
        String gender,
        java.util.Set<Role> roles,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        boolean profileComplete) {
}
