package com.yavor.server.notification.internal.dto.request;

public record UpdateNotificationPreferencesRequest(
        Boolean taskAssignmentEnabled,
        Boolean deadlineReminderEnabled
) {
}
