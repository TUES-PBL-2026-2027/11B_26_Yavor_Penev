package com.yavor.server.task.internal.dto.request;

import com.yavor.server.task.api.TaskPriority;
import com.yavor.server.task.api.TaskStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.Instant;
import java.util.UUID;

public record TaskFilterRequest(
        @Size(max = 200)
        String search,
        TaskStatus status,
        TaskPriority priority,
        UUID assigneeUserId,
        Boolean unassigned,
        Boolean overdue,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
        Instant dueFrom,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
        Instant dueTo,
        @Schema(defaultValue = "CREATED_AT")
        TaskSortBy sortBy,
        @Schema(defaultValue = "DESC")
        Sort.Direction direction,
        @Min(0)
        @Schema(defaultValue = "0")
        Integer page,
        @Min(1)
        @Max(100)
        @Schema(defaultValue = "50")
        Integer size
) {
}
