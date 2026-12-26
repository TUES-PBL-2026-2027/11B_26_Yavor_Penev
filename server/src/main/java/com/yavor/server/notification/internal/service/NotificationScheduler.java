package com.yavor.server.notification.internal.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "app.notification.scheduler-enabled", havingValue = "true")
public class NotificationScheduler {

    private static final Logger logger = LoggerFactory.getLogger(NotificationScheduler.class);

    private final EmailNotificationService emailNotificationService;
    private final TaskNotificationDeliveryService taskNotificationDeliveryService;
    private final TaskReminderService taskReminderService;
    private final int batchSize;

    public NotificationScheduler(EmailNotificationService emailNotificationService, TaskNotificationDeliveryService taskNotificationDeliveryService,
                                 TaskReminderService taskReminderService, @Value("${app.notification.batch-size}") int batchSize) {
        this.emailNotificationService = emailNotificationService;
        this.taskNotificationDeliveryService = taskNotificationDeliveryService;
        this.taskReminderService = taskReminderService;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${app.notification.reminder-interval-ms}", initialDelayString = "${app.notification.reminder-interval-ms}")
    public void scheduleReminders() {
        taskReminderService.enqueueReminders(Instant.now());
    }

    @Scheduled(fixedDelayString = "${app.notification.delivery-interval-ms}")
    public void deliverPendingNotifications() {
        for (UUID notificationId : emailNotificationService.findReadyIds(Instant.now(), batchSize)) {
            try {
                taskNotificationDeliveryService.deliver(notificationId, Instant.now());
            } catch (RuntimeException exception) {
                logger.warn("Could not process email notification {}", notificationId, exception);
            }
        }
    }
}
