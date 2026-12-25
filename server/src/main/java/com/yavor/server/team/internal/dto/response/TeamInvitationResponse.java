package com.yavor.server.team.internal.dto.response;

import com.yavor.server.team.internal.entity.InvitationStatus;

import java.time.Instant;
import java.util.UUID;

public record TeamInvitationResponse(
        UUID invitationId,
        UUID teamId,
        String teamName,
        UUID invitedByUserId,
        String invitedByName,
        String invitedEmail,
        InvitationStatus status,
        Instant expiresAt,
        Instant createdAt,
        Instant respondedAt
) {
}
