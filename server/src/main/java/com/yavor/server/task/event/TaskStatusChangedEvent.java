package com.yavor.server.task.event;

import com.yavor.server.task.api.TaskStatus;

import java.util.UUID;

public record TaskStatusChangedEvent(UUID taskId, UUID teamId, TaskStatus previousStatus, TaskStatus status) {
}
