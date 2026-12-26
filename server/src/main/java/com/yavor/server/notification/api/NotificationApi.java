package com.yavor.server.notification.api;

import java.time.Instant;

public interface NotificationApi {

    void sendVerificationEmail(String recipient, String code, long expirationMinutes);

    void sendPasswordResetEmail(String recipient, String code, long expirationMinutes);
    void sendTeamInvitationEmail(String recipient, String teamName, String inviterName, String invitationLink, long expirationDays);
    void sendTaskAssignmentEmail(String recipient, String teamName, String taskTitle, Instant dueAt, String tasksLink);
    void sendTaskDeadlineChangedEmail(String recipient, String teamName, String taskTitle, Instant dueAt, String tasksLink);
    void sendUpcomingDeadlineEmail(String recipient, String teamName, String taskTitle, Instant dueAt, String tasksLink);
    void sendOverdueTaskEmail(String recipient, String teamName, String taskTitle, Instant dueAt, String tasksLink);
}
