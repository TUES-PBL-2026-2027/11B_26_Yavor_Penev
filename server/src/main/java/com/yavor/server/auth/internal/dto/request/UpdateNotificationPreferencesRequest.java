package com.yavor.server.auth.internal.dto.request;

import jakarta.validation.constraints.NotNull;

public record UpdateNotificationPreferencesRequest(
        @NotNull
        Boolean taskAssignmentEnabled,

        @NotNull
        Boolean deadlineReminderEnabled
) {
}
