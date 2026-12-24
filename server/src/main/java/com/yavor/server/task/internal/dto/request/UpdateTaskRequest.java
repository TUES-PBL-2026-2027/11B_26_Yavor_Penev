package com.yavor.server.task.internal.dto.request;

import com.yavor.server.task.api.TaskPriority;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record UpdateTaskRequest(
        @Pattern(regexp = "(?sU).*\\S.*", message = "must not be blank")
        @Size(max = 160)
        String title,
        String description,
        TaskPriority priority,
        Instant dueAt,
        Boolean clearDeadline
) {
}
