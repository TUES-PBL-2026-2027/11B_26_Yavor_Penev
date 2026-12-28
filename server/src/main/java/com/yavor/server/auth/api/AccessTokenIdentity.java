package com.yavor.server.auth.api;

import java.time.Instant;
import java.util.UUID;

public record AccessTokenIdentity(
        UUID userId,
        UUID sessionId,
        String role,
        Instant expiresAt
) {
}
