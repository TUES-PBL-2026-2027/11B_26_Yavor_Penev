package com.yavor.server.auth.internal.repository;

import java.time.Instant;
import java.util.UUID;

public record UserSessionActivity(UUID userId, Instant lastSessionActivityAt, long activeSessions) {
}
