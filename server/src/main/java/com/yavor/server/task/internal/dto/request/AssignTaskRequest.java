package com.yavor.server.task.internal.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AssignTaskRequest(
        @NotNull
        UUID assigneeUserId
) {
}
