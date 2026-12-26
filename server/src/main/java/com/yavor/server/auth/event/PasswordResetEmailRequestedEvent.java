package com.yavor.server.auth.event;

import java.util.UUID;

public record PasswordResetEmailRequestedEvent(UUID userId, String email, String code, long expirationMinutes) {

    @Override
    public String toString() {
        return "PasswordResetEmailRequestedEvent[userId=" + userId + "]";
    }
}
