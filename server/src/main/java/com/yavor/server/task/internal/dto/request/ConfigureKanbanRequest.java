package com.yavor.server.task.internal.dto.request;

import com.yavor.server.task.api.TaskStatus;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ConfigureKanbanRequest(
        @NotEmpty
        @Size(max = 6)
        List<@NotNull TaskStatus> statuses
) {
}
