package com.yavor.server.notification.api;

import java.util.UUID;

public interface NotificationPreferencesApi {

    void initializePreferences(UUID userId);
    NotificationPreferencesView getPreferences(UUID userId);
    NotificationPreferencesView updatePreferences(UUID userId, boolean taskAssignmentEnabled, boolean deadlineReminderEnabled);
}
