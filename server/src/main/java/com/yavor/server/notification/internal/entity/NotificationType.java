package com.yavor.server.notification.internal.entity;

public enum NotificationType {
    EMAIL_VERIFICATION,
    PASSWORD_RESET,
    TEAM_INVITATION,
    TASK_ASSIGNMENT,
    TASK_DEADLINE_CHANGED,
    UPCOMING_DEADLINE,
    OVERDUE_TASK;

    public boolean isReminder() {
        return this == UPCOMING_DEADLINE || this == OVERDUE_TASK;
    }
}
