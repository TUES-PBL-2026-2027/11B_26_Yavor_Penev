package com.yavor.server.notification.internal.service;

import com.yavor.server.exception.custom.ResourceNotFoundException;
import com.yavor.server.notification.api.NotificationPreferencesApi;
import com.yavor.server.notification.api.NotificationPreferencesView;
import com.yavor.server.notification.internal.entity.NotificationPreferences;
import com.yavor.server.notification.internal.repository.NotificationPreferencesRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class NotificationPreferencesService implements NotificationPreferencesApi {

    private final NotificationPreferencesRepository notificationPreferencesRepository;

    public NotificationPreferencesService(NotificationPreferencesRepository notificationPreferencesRepository) {
        this.notificationPreferencesRepository = notificationPreferencesRepository;
    }

    @Override
    @Transactional
    public void initializePreferences(UUID userId) {
        notificationPreferencesRepository.initializeForUser(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationPreferencesView getPreferences(UUID userId) {
        return notificationPreferencesRepository.findById(userId)
                .map(this::toView)
                .orElseGet(() -> new NotificationPreferencesView(true, true));
    }

    @Override
    @Transactional
    public NotificationPreferencesView updatePreferences(UUID userId, boolean taskAssignmentEnabled, boolean deadlineReminderEnabled) {
        notificationPreferencesRepository.initializeForUser(userId);

        NotificationPreferences preferences = notificationPreferencesRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification preferences not found"));

        preferences.setTaskAssignmentEnabled(taskAssignmentEnabled);
        preferences.setDeadlineReminderEnabled(deadlineReminderEnabled);

        return toView(preferences);
    }

    private NotificationPreferencesView toView(NotificationPreferences preferences) {
        return new NotificationPreferencesView(preferences.isTaskAssignmentEnabled(), preferences.isDeadlineReminderEnabled());
    }
}
