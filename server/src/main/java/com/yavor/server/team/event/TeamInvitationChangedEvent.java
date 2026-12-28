package com.yavor.server.team.event;

import java.util.UUID;

/** A minimal cache-invalidation signal; never contains an invitation token. */
public record TeamInvitationChangedEvent(UUID recipientId, UUID inviterId) {}
