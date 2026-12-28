package com.yavor.server.notification.internal.service;

import com.yavor.server.auth.api.AuthApi;
import com.yavor.server.auth.api.UserSummary;
import com.yavor.server.exception.custom.EmailDeliveryException;
import com.yavor.server.notification.api.NotificationApi;
import com.yavor.server.notification.internal.entity.EmailNotification;
import com.yavor.server.notification.internal.entity.NotificationStatus;
import com.yavor.server.notification.internal.entity.NotificationType;
import com.yavor.server.notification.internal.repository.EmailNotificationRepository;
import com.yavor.server.task.api.TaskApi;
import com.yavor.server.task.api.TaskStatus;
import com.yavor.server.task.api.TaskSummary;
import com.yavor.server.team.api.TeamApi;
import com.yavor.server.team.api.TeamSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
public class TaskNotificationDeliveryService {

    private static final Logger logger = LoggerFactory.getLogger(TaskNotificationDeliveryService.class);

    private final EmailNotificationRepository emailNotificationRepository;
    private final EmailNotificationService emailNotificationService;
    private final NotificationApi notificationApi;
    private final TaskApi taskApi;
    private final AuthApi authApi;
    private final TeamApi teamApi;
    private final String invitationUrl;
    private final int maxAttempts;
    private final long retryDelaySeconds;

    public TaskNotificationDeliveryService(
            EmailNotificationRepository emailNotificationRepository,
            EmailNotificationService emailNotificationService,
            NotificationApi notificationApi,
            TaskApi taskApi,
            AuthApi authApi,
            TeamApi teamApi,
            @Value("${app.team.invitation-url}") String invitationUrl,
            @Value("${app.notification.max-attempts}") int maxAttempts,
            @Value("${app.notification.retry-delay-seconds}") long retryDelaySeconds
    ) {
        this.emailNotificationRepository = emailNotificationRepository;
        this.emailNotificationService = emailNotificationService;
        this.notificationApi = notificationApi;
        this.taskApi = taskApi;
        this.authApi = authApi;
        this.teamApi = teamApi;
        this.invitationUrl = invitationUrl;
        this.maxAttempts = maxAttempts;
        this.retryDelaySeconds = retryDelaySeconds;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void deliver(UUID notificationId, Instant now) {
        // Serialize delivery attempts for the same notification.
        EmailNotification notification = emailNotificationRepository.findByIdForUpdate(notificationId).orElse(null);
        if (notification == null || notification.getStatus() != NotificationStatus.PENDING || notification.getNextAttemptAt().isAfter(now)) {
            return;
        }

        TaskSummary task = taskApi.findTaskById(notification.getTaskId()).orElse(null);
        UserSummary recipient = authApi.findUserById(notification.getUserId()).orElse(null);
        if (!isRelevant(notification, task, recipient, now)) {
            notification.setStatus(NotificationStatus.SKIPPED);
            return;
        }

        TeamSummary team = teamApi.findTeamById(task.teamId()).orElse(null);
        if (team == null || !teamApi.isMember(task.teamId(), recipient.userId())) {
            notification.setStatus(NotificationStatus.SKIPPED);
            return;
        }

        notification.setAttemptCount(notification.getAttemptCount() + 1);
        try {
            sendEmail(notification.getType(), recipient, task, team);
            notification.setStatus(NotificationStatus.SENT);
            notification.setSentAt(now);
        } catch (EmailDeliveryException exception) {
            if (notification.getAttemptCount() >= maxAttempts) {
                notification.setStatus(NotificationStatus.FAILED);
            } else {
                notification.setNextAttemptAt(now.plusSeconds(retryDelaySeconds));
            }
            logger.warn("Email notification {} failed on attempt {}", notificationId, notification.getAttemptCount());
        }
    }

    private boolean isRelevant(EmailNotification notification, TaskSummary task, UserSummary recipient, Instant now) {
        if (task == null || recipient == null || !recipient.active() || !recipient.emailVerified()
                || !notification.getUserId().equals(task.assigneeUserId())
                || !emailNotificationService.isEnabled(notification.getUserId(), notification.getType())) {
            return false;
        }

        NotificationType type = notification.getType();
        if (type != NotificationType.TASK_ASSIGNMENT && !Objects.equals(notification.getDueAt(), task.dueAt())) {
            return false;
        }

        if (type.isReminder()) {
            return task.status() != TaskStatus.DONE && task.dueAt() != null
                    && (type == NotificationType.UPCOMING_DEADLINE ? task.dueAt().isAfter(now) : task.dueAt().isBefore(now));
        }

        return true;
    }

    private void sendEmail(NotificationType type, UserSummary recipient, TaskSummary task, TeamSummary team) {
        String tasksLink = UriComponentsBuilder.fromUriString(invitationUrl)
                .replacePath("/teams/{teamId}/tasks")
                .replaceQuery(null)
                .fragment(null)
                .buildAndExpand(team.teamId())
                .toUriString();

        switch (type) {
            case TASK_ASSIGNMENT -> notificationApi.sendTaskAssignmentEmail(recipient.email(), team.name(), task.title(), task.dueAt(), tasksLink);
            case TASK_DEADLINE_CHANGED -> notificationApi.sendTaskDeadlineChangedEmail(recipient.email(), team.name(), task.title(), task.dueAt(), tasksLink);
            case UPCOMING_DEADLINE -> notificationApi.sendUpcomingDeadlineEmail(recipient.email(), team.name(), task.title(), task.dueAt(), tasksLink);
            case OVERDUE_TASK -> notificationApi.sendOverdueTaskEmail(recipient.email(), team.name(), task.title(), task.dueAt(), tasksLink);
            default -> throw new IllegalStateException("Unsupported task notification type: " + type);
        }
    }
}
