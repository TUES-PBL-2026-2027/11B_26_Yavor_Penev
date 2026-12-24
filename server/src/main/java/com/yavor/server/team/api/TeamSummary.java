package com.yavor.server.team.api;

import java.util.UUID;

public record TeamSummary(
        UUID teamId,
        String name,
        String description
) {
}
