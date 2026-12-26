package com.yavor.server.admin.internal.service;

import com.yavor.server.admin.internal.dto.response.AdminMetricsResponse;
import com.yavor.server.admin.internal.dto.response.SystemMetricsResponse;
import com.yavor.server.auth.api.AuthAdminApi;
import com.yavor.server.auth.api.AuthMetrics;
import com.yavor.server.chat.api.ChatMetricsApi;
import com.yavor.server.notification.api.NotificationMetricsApi;
import com.yavor.server.task.api.TaskMetricsApi;
import com.yavor.server.team.api.TeamMetricsApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class AdminMetricsService {

    private final AuthAdminApi authAdminApi;
    private final TeamMetricsApi teamMetricsApi;
    private final TaskMetricsApi taskMetricsApi;
    private final ChatMetricsApi chatMetricsApi;
    private final NotificationMetricsApi notificationMetricsApi;

    public AdminMetricsService(AuthAdminApi authAdminApi, TeamMetricsApi teamMetricsApi, TaskMetricsApi taskMetricsApi,
                               ChatMetricsApi chatMetricsApi, NotificationMetricsApi notificationMetricsApi) {
        this.authAdminApi = authAdminApi;
        this.teamMetricsApi = teamMetricsApi;
        this.taskMetricsApi = taskMetricsApi;
        this.chatMetricsApi = chatMetricsApi;
        this.notificationMetricsApi = notificationMetricsApi;
    }

    @Transactional(readOnly = true)
    public AdminMetricsResponse getMetrics(UUID administratorId) {
        Instant now = Instant.now();
        AuthMetrics users = authAdminApi.getMetrics(administratorId, now);

        return new AdminMetricsResponse(users, teamMetricsApi.getMetrics(), taskMetricsApi.getMetrics(now),
                chatMetricsApi.getMetrics(now), notificationMetricsApi.getMetrics(), getSystemMetrics(), now);
    }

    private SystemMetricsResponse getSystemMetrics() {
        MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        long uptimeSeconds = TimeUnit.MILLISECONDS.toSeconds(ManagementFactory.getRuntimeMXBean().getUptime());

        return new SystemMetricsResponse(uptimeSeconds, heap.getUsed(), heap.getMax(), Runtime.getRuntime().availableProcessors());
    }
}
