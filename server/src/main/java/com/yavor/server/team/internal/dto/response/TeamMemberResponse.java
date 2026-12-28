package com.yavor.server.team.internal.dto.response;

import com.yavor.server.team.api.TeamRole;

import java.time.Instant;
import java.util.UUID;

public record TeamMemberResponse(
        UUID userId,
        String firstName,
        String lastName,
        String email,
        TeamRole role,
        boolean active,
        String avatarUrl,
        boolean customAvatar,
        Instant joinedAt
) {
}
