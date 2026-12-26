package com.yavor.server.notification.internal.service;

import com.yavor.server.exception.custom.EmailDeliveryException;
import com.yavor.server.notification.api.NotificationMetrics;
import com.yavor.server.notification.api.NotificationMetricsApi;
import com.yavor.server.notification.api.NotificationPreferencesApi;
import com.yavor.server.notification.api.NotificationPreferencesView;
import com.yavor.server.notification.internal.entity.EmailNotification;
import com.yavor.server.notification.internal.entity.NotificationStatus;
import com.yavor.server.notification.internal.entity.NotificationType;
import com.yavor.server.notification.internal.repository.EmailNotificationRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class EmailNotificationService implements NotificationMetricsApi {

    private final EmailNotificationRepository emailNotificationRepository;
    private final NotificationPreferencesApi notificationPreferencesApi;

    public EmailNotificationService(EmailNotificationRepository emailNotificationRepository, NotificationPreferencesApi notificationPreferencesApi) {
        this.emailNotificationRepository = emailNotificationRepository;
        this.notificationPreferencesApi = notificationPreferencesApi;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW, noRollbackFor = EmailDeliveryException.class)
    public void deliverImmediate(UUID userId, NotificationType type, Runnable sendEmail) {
        EmailNotification notification = createNotification(userId, null, type, null, Instant.now());
        notification.setAttemptCount(1);
        emailNotificationRepository.saveAndFlush(notification);

        try {
            sendEmail.run();
            notification.setStatus(NotificationStatus.SENT);
            notification.setSentAt(Instant.now());
        } catch (EmailDeliveryException exception) {
            notification.setStatus(NotificationStatus.FAILED);
            throw exception;
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueueTask(UUID userId, UUID taskId, NotificationType type, Instant dueAt) {
        if (userId == null || !isEnabled(userId, type)) {
            return;
        }

        emailNotificationRepository.save(createNotification(userId, taskId, type, dueAt, Instant.now()));
    }

    @Transactional
    public void enqueueReminder(UUID userId, UUID taskId, NotificationType type, Instant dueAt, Instant now) {
        if (isEnabled(userId, type)) {
            emailNotificationRepository.enqueueReminder(userId, taskId, type.name(), dueAt, now);
        }
    }

    @Transactional(readOnly = true)
    public List<UUID> findReadyIds(Instant now, int batchSize) {
        return emailNotificationRepository.findReadyIds(NotificationStatus.PENDING, now, PageRequest.of(0, batchSize));
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationMetrics getMetrics() {
        return new NotificationMetrics(emailNotificationRepository.countByStatus(NotificationStatus.PENDING), emailNotificationRepository.countByStatus(NotificationStatus.SENT),
                emailNotificationRepository.countByStatus(NotificationStatus.FAILED), emailNotificationRepository.countByStatus(NotificationStatus.SKIPPED));
    }

    boolean isEnabled(UUID userId, NotificationType type) {
        NotificationPreferencesView preferences = notificationPreferencesApi.getPreferences(userId);
        return type == NotificationType.TASK_ASSIGNMENT ? preferences.taskAssignmentEnabled() : preferences.deadlineReminderEnabled();
    }

    private EmailNotification createNotification(UUID userId, UUID taskId, NotificationType type, Instant dueAt, Instant now) {
        EmailNotification notification = new EmailNotification();
        notification.setUserId(userId);
        notification.setTaskId(taskId);
        notification.setType(type);
        notification.setDueAt(dueAt);
        notification.setCreatedAt(now);
        notification.setNextAttemptAt(now);
        return notification;
    }
}
