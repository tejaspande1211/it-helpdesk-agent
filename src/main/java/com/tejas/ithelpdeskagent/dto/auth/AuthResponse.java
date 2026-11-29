package com.tejas.ithelpdeskagent.dto.auth;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn
) {}