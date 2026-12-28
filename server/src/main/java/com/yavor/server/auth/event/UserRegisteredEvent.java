package com.yavor.server.auth.event;

import java.util.UUID;

public record UserRegisteredEvent(UUID userId) {
}
