package com.yavor.server.task.internal.dto.request;

import com.yavor.server.task.api.TaskStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateTaskStatusRequest(
        @NotNull
        TaskStatus status
) {
}
