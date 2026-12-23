package com.yavor.server.auth.api;

import java.util.UUID;

public record UserSummary(
        UUID userId,
        String email,
        String firstName,
        String lastName,
        boolean active,
        boolean emailVerified,
        boolean customAvatar
) {
}
