package com.yavor.server.team.internal.dto.response;

import com.yavor.server.team.api.TeamRole;

import java.time.Instant;
import java.util.UUID;

public record TeamResponse(
        UUID teamId,
        String name,
        String description,
        TeamRole role,
        Instant createdAt,
        Instant updatedAt
) {
}
