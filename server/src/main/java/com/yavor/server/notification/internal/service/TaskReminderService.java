package com.yavor.server.notification.internal.service;

import com.yavor.server.notification.internal.entity.NotificationType;
import com.yavor.server.task.api.TaskApi;
import com.yavor.server.task.api.TaskSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class TaskReminderService {

    private static final Logger logger = LoggerFactory.getLogger(TaskReminderService.class);

    private final TaskApi taskApi;
    private final EmailNotificationService emailNotificationService;
    private final long reminderHours;

    public TaskReminderService(TaskApi taskApi, EmailNotificationService emailNotificationService, @Value("${app.notification.reminder-hours}") long reminderHours) {
        this.taskApi = taskApi;
        this.emailNotificationService = emailNotificationService;
        this.reminderHours = reminderHours;
    }

    public void enqueueReminders(Instant now) {
        enqueue(taskApi.findAssignedTasksDueBetween(now, now.plus(reminderHours, ChronoUnit.HOURS)), NotificationType.UPCOMING_DEADLINE, now);
        enqueue(taskApi.findOverdueAssignedTasks(now), NotificationType.OVERDUE_TASK, now);
    }

    private void enqueue(List<TaskSummary> tasks, NotificationType type, Instant now) {
        for (TaskSummary task : tasks) {
            try {
                emailNotificationService.enqueueReminder(task.assigneeUserId(), task.taskId(), type, task.dueAt(), now);
            } catch (RuntimeException exception) {
                logger.warn("Could not queue reminder for task {}", task.taskId(), exception);
            }
        }
    }
}
