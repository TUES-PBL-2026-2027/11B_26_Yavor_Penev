package com.yavor.server.task.api;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskApi {

    Optional<TaskSummary> findTaskById(UUID taskId);
    List<TaskSummary> findAssignedTasksDueBetween(Instant from, Instant to);
    List<TaskSummary> findOverdueAssignedTasks(Instant now);
}
