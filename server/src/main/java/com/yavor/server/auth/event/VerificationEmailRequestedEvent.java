package com.yavor.server.auth.event;

import java.util.UUID;

public record VerificationEmailRequestedEvent(UUID userId, String email, String code, long expirationMinutes) {

    @Override
    public String toString() {
        return "VerificationEmailRequestedEvent[userId=" + userId + "]";
    }
}
