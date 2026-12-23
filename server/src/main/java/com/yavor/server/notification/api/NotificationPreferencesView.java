package com.yavor.server.notification.api;

public record NotificationPreferencesView(
        boolean taskAssignmentEnabled,
        boolean deadlineReminderEnabled
) {
}
