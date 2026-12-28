package com.yavor.server.task.event;

import java.time.Instant;
import java.util.UUID;

public record TaskDeadlineChangedEvent(UUID taskId, UUID teamId, UUID assigneeUserId, Instant previousDueAt, Instant dueAt) {
}
