package com.app.nurseryServer.dto;

public record LoginRequest(
        String email,
        String password
) {
}
