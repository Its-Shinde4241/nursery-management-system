package com.app.nersuryServer.dto;

import java.time.LocalDateTime;

public record UserResponse(
        String userId,
        String name,
        String email,
        String profileImageUrl,
        String googleId,
        AuthProvider authProvider,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        java.util.Set<Role> roles) {
}
