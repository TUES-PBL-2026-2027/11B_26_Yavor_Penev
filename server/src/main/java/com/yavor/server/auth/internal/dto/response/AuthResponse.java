package com.yavor.server.auth.internal.dto.response;

public record AuthResponse(
        String accessToken,
        long expiresIn
) {
}
