package com.yavor.server.notification.internal.service;

import com.yavor.server.auth.event.PasswordResetEmailRequestedEvent;
import com.yavor.server.auth.event.UserRegisteredEvent;
import com.yavor.server.auth.event.VerificationEmailRequestedEvent;
import com.yavor.server.notification.api.NotificationApi;
import com.yavor.server.notification.api.NotificationPreferencesApi;
import com.yavor.server.notification.internal.entity.NotificationType;
import com.yavor.server.task.event.TaskAssignmentChangedEvent;
import com.yavor.server.task.event.TaskDeadlineChangedEvent;
import com.yavor.server.team.event.TeamInvitationEmailRequestedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    private final NotificationApi notificationApi;
    private final NotificationPreferencesApi notificationPreferencesApi;
    private final EmailNotificationService emailNotificationService;

    public NotificationEventListener(NotificationApi notificationApi, NotificationPreferencesApi notificationPreferencesApi, EmailNotificationService emailNotificationService) {
        this.notificationApi = notificationApi;
        this.notificationPreferencesApi = notificationPreferencesApi;
        this.emailNotificationService = emailNotificationService;
    }

    @EventListener
    public void onUserRegistered(UserRegisteredEvent event) {
        notificationPreferencesApi.initializePreferences(event.userId());
    }

    @EventListener
    public void onVerificationEmailRequested(VerificationEmailRequestedEvent event) {
        emailNotificationService.deliverImmediate(event.userId(), NotificationType.EMAIL_VERIFICATION,
                () -> notificationApi.sendVerificationEmail(event.email(), event.code(), event.expirationMinutes()));
    }

    @EventListener
    public void onPasswordResetEmailRequested(PasswordResetEmailRequestedEvent event) {
        emailNotificationService.deliverImmediate(event.userId(), NotificationType.PASSWORD_RESET,
                () -> notificationApi.sendPasswordResetEmail(event.email(), event.code(), event.expirationMinutes()));
    }

    @EventListener
    public void onTeamInvitationEmailRequested(TeamInvitationEmailRequestedEvent event) {
        emailNotificationService.deliverImmediate(event.recipientUserId(), NotificationType.TEAM_INVITATION,
                () -> notificationApi.sendTeamInvitationEmail(event.email(), event.teamName(), event.inviterName(), event.invitationLink(), event.expirationDays()));
    }

    @EventListener
    public void onTaskAssignmentChanged(TaskAssignmentChangedEvent event) {
        // Queue the email in the same transaction as the task change.
        emailNotificationService.enqueueTask(event.assigneeUserId(), event.taskId(), NotificationType.TASK_ASSIGNMENT, null);
    }

    @EventListener
    public void onTaskDeadlineChanged(TaskDeadlineChangedEvent event) {
        emailNotificationService.enqueueTask(event.assigneeUserId(), event.taskId(), NotificationType.TASK_DEADLINE_CHANGED, event.dueAt());
    }
}
