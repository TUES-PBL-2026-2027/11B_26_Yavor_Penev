package com.yavor.server.task.api;

import java.time.Instant;
import java.util.UUID;

public record TaskSummary(
        UUID taskId,
        UUID teamId,
        UUID createdByUserId,
        UUID assigneeUserId,
        String title,
        TaskStatus status,
        TaskPriority priority,
        Instant dueAt,
        Instant updatedAt
) {
}
