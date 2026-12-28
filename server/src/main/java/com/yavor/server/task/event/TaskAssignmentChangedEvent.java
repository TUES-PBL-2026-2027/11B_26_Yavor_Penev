package com.yavor.server.task.event;

import java.util.UUID;

public record TaskAssignmentChangedEvent(UUID taskId, UUID teamId, UUID previousAssigneeUserId, UUID assigneeUserId) {
}
