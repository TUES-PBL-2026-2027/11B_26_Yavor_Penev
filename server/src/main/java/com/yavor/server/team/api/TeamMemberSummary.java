package com.yavor.server.team.api;

import java.time.Instant;
import java.util.UUID;

public record TeamMemberSummary(
        UUID userId,
        TeamRole role,
        Instant joinedAt
) {
}
