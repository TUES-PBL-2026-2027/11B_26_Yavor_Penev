package com.yavor.server.task.internal.dto.response;

import com.yavor.server.task.api.TaskPriority;
import com.yavor.server.task.api.TaskStatus;

import java.time.Instant;
import java.util.UUID;

public record TaskResponse(
        UUID taskId,
        UUID teamId,
        UUID createdByUserId,
        String createdByName,
        UUID assigneeUserId,
        String assigneeName,
        String title,
        String description,
        TaskStatus status,
        TaskPriority priority,
        Instant dueAt,
        boolean overdue,
        Instant createdAt,
        Instant updatedAt
) {
}
