package com.yavor.server.task.internal.dto.response;

import com.yavor.server.task.api.TaskStatus;
import java.util.List;
import java.util.UUID;

public record TeamTaskStatistics(long total, long completed, long overdue, List<StatusCount> counts) {
    public record StatusCount(UUID assigneeUserId, TaskStatus status, long count) {}
}
