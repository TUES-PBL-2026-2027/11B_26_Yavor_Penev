package com.yavor.server.auth.internal.dto.response;

import com.yavor.server.auth.internal.entity.SystemRole;

import java.time.Instant;
import java.util.UUID;

public record ProfileResponse(
        UUID userId,
        String email,
        String firstName,
        String lastName,
        SystemRole systemRole,
        boolean emailVerified,
        String avatarUrl,
        boolean customAvatar,
        Instant createdAt,
        Instant updatedAt
) {
}
