package com.yavor.server.task.internal.dto.request;

import com.yavor.server.task.api.TaskPriority;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record CreateTaskRequest(
        @NotBlank
        @Size(max = 160)
        String title,
        String description,
        @Schema(defaultValue = "MEDIUM")
        TaskPriority priority,
        Instant dueAt,
        UUID assigneeUserId
) {
}
