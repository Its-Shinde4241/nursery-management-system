package com.app.nersuryServer.dto;

public record LoginRequest(
        String email,
        String password
) {
}
