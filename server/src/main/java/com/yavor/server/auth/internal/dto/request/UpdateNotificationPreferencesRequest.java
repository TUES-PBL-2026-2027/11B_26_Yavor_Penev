package com.yavor.server.auth.internal.dto.request;

public record UpdateNotificationPreferencesRequest(
        Boolean taskAssignmentEnabled,
        Boolean deadlineReminderEnabled
) {
}
