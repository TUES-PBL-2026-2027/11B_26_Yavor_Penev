package com.yavor.server.task.internal.dto.response;

import com.yavor.server.task.api.TaskStatus;

import java.util.List;
import java.util.UUID;

public record KanbanResponse(
        UUID teamId,
        List<TaskStatus> enabledStatuses,
        List<TaskStatus> availableStatuses
) {
}
