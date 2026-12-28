package com.yavor.server.admin.internal.dto.response;

import com.yavor.server.auth.api.AuthMetrics;
import com.yavor.server.chat.api.ChatMetrics;
import com.yavor.server.notification.api.NotificationMetrics;
import com.yavor.server.task.api.TaskMetrics;
import com.yavor.server.team.api.TeamMetrics;

import java.time.Instant;

public record AdminMetricsResponse(
        AuthMetrics users,
        TeamMetrics teams,
        TaskMetrics tasks,
        ChatMetrics chat,
        NotificationMetrics notifications,
        SystemMetricsResponse system,
        Instant generatedAt
) {
}
