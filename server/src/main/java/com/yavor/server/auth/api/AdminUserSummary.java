package com.yavor.server.auth.api;

import java.time.Instant;
import java.util.UUID;

public record AdminUserSummary(
        UUID userId,
        String email,
        String firstName,
        String lastName,
        SystemRole systemRole,
        boolean active,
        boolean emailVerified,
        Instant lockedUntil,
        Instant createdAt,
        Instant updatedAt,
        Instant lastSessionActivityAt,
        long activeSessions
) {
}
