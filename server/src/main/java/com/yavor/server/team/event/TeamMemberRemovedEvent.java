package com.yavor.server.team.event;

import java.util.UUID;

public record TeamMemberRemovedEvent(UUID teamId, UUID userId) {
}
