package com.yavor.server.notification.internal.service;

import com.yavor.server.auth.event.VerificationEmailRequestedEvent;
import com.yavor.server.exception.custom.EmailDeliveryException;
import com.yavor.server.notification.api.NotificationApi;
import com.yavor.server.notification.api.NotificationPreferencesApi;
import com.yavor.server.notification.internal.entity.EmailNotification;
import com.yavor.server.notification.internal.entity.NotificationStatus;
import com.yavor.server.notification.internal.entity.NotificationType;
import com.yavor.server.notification.internal.repository.EmailNotificationRepository;
import com.yavor.server.task.api.TaskStatus;
import com.yavor.server.task.internal.dto.request.AssignTaskRequest;
import com.yavor.server.task.internal.dto.request.CreateTaskRequest;
import com.yavor.server.task.internal.dto.request.UpdateTaskRequest;
import com.yavor.server.task.internal.dto.request.UpdateTaskStatusRequest;
import com.yavor.server.task.internal.service.TaskService;
import com.yavor.server.team.internal.dto.request.CreateTeamRequest;
import com.yavor.server.team.internal.service.TeamService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@SpringBootTest
@ActiveProfiles("test")
class NotificationIntegrationTests {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TeamService teamService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private EmailNotificationRepository emailNotificationRepository;

    @Autowired
    private NotificationPreferencesApi notificationPreferencesApi;

    @Autowired
    private TaskReminderService taskReminderService;

    @Autowired
    private TaskNotificationDeliveryService taskNotificationDeliveryService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @MockitoBean
    private NotificationApi notificationApi;

    private UUID ownerId;
    private UUID memberId;
    private UUID teamId;

    @BeforeEach
    void setUp() {
        ownerId = createUser();
        memberId = createUser();
        teamId = teamService.createTeam(ownerId, new CreateTeamRequest("Notification team", null)).teamId();
        jdbcTemplate.update("INSERT INTO team_members (team_id, user_id, role) VALUES (?, ?, 'MEMBER')", teamId, memberId);
    }

    @AfterEach
    void cleanUp() {
        teamService.deleteTeam(teamId, ownerId);
        jdbcTemplate.update("DELETE FROM users WHERE id IN (?, ?)", ownerId, memberId);
    }

    @Test
    void queuesAndDeliversAssignmentsReassignmentsAndDeadlineChanges() {
        Instant deadline = Instant.now().truncatedTo(ChronoUnit.SECONDS).plusSeconds(3600);
        UUID taskId = createTask(memberId, deadline);
        EmailNotification assignment = findNotification(taskId, NotificationType.TASK_ASSIGNMENT);
        assertThat(assignment.getStatus()).isEqualTo(NotificationStatus.PENDING);
        verifyNoInteractions(notificationApi);

        deliver(assignment);
        verify(notificationApi).sendTaskAssignmentEmail(email(memberId), "Notification team", "Task", deadline, tasksLink());
        assertThat(reload(assignment).getStatus()).isEqualTo(NotificationStatus.SENT);

        Instant newDeadline = deadline.plusSeconds(3600);
        changeDeadline(taskId, newDeadline, false);
        changeDeadline(taskId, newDeadline, false);
        EmailNotification changed = findNotification(taskId, NotificationType.TASK_DEADLINE_CHANGED);
        deliver(changed);
        verify(notificationApi).sendTaskDeadlineChangedEmail(email(memberId), "Notification team", "Task", newDeadline, tasksLink());

        taskService.assignTask(teamId, taskId, ownerId, new AssignTaskRequest(ownerId));
        EmailNotification reassigned = notifications(taskId, NotificationType.TASK_ASSIGNMENT).stream()
                .filter(notification -> notification.getUserId().equals(ownerId)).findFirst().orElseThrow();
        deliver(reassigned);
        verify(notificationApi).sendTaskAssignmentEmail(email(ownerId), "Notification team", "Task", newDeadline, tasksLink());

        changeDeadline(taskId, null, true);
        EmailNotification removed = notifications(taskId, NotificationType.TASK_DEADLINE_CHANGED).stream()
                .filter(notification -> notification.getDueAt() == null).findFirst().orElseThrow();
        deliver(removed);
        verify(notificationApi).sendTaskDeadlineChangedEmail(email(ownerId), "Notification team", "Task", null, tasksLink());
    }

    @Test
    void respectsIndependentPreferencesAndSkipsStaleNotifications() {
        notificationPreferencesApi.updatePreferences(memberId, false, true);
        Instant deadline = Instant.now().truncatedTo(ChronoUnit.SECONDS).plusSeconds(3600);
        UUID taskId = createTask(memberId, deadline);
        assertThat(notifications(taskId, NotificationType.TASK_ASSIGNMENT)).isEmpty();

        changeDeadline(taskId, deadline.plusSeconds(60), false);
        EmailNotification pending = findNotification(taskId, NotificationType.TASK_DEADLINE_CHANGED);
        notificationPreferencesApi.updatePreferences(memberId, true, false);
        deliver(pending);
        assertThat(reload(pending).getStatus()).isEqualTo(NotificationStatus.SKIPPED);

        UUID secondTask = createTask(memberId, deadline);
        EmailNotification assignment = findNotification(secondTask, NotificationType.TASK_ASSIGNMENT);
        taskService.assignTask(teamId, secondTask, ownerId, new AssignTaskRequest(ownerId));
        deliver(assignment);
        assertThat(reload(assignment).getStatus()).isEqualTo(NotificationStatus.SKIPPED);
        changeDeadline(taskId, deadline.plusSeconds(120), false);
        assertThat(notifications(taskId, NotificationType.TASK_DEADLINE_CHANGED)).hasSize(1);
        verifyNoInteractions(notificationApi);
    }

    @Test
    void queuesEachReminderOnceAndIgnoresCompletedUnassignedAndDistantTasks() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant upcomingDeadline = now.plus(2, ChronoUnit.HOURS);
        Instant overdueDeadline = now.minus(2, ChronoUnit.HOURS);
        UUID upcoming = createTask(memberId, upcomingDeadline);
        UUID overdue = createTask(memberId, overdueDeadline);
        UUID distant = createTask(memberId, now.plus(30, ChronoUnit.HOURS));
        UUID unassigned = createTask(null, upcomingDeadline);
        UUID completed = createTask(memberId, overdueDeadline);
        taskService.updateTaskStatus(teamId, completed, ownerId, new UpdateTaskStatusRequest(TaskStatus.DONE));

        taskReminderService.enqueueReminders(now);
        taskReminderService.enqueueReminders(now);

        EmailNotification upcomingReminder = findNotification(upcoming, NotificationType.UPCOMING_DEADLINE);
        EmailNotification overdueReminder = findNotification(overdue, NotificationType.OVERDUE_TASK);
        for (UUID taskId : List.of(distant, unassigned, completed)) {
            assertThat(notifications(taskId, NotificationType.UPCOMING_DEADLINE)).isEmpty();
            assertThat(notifications(taskId, NotificationType.OVERDUE_TASK)).isEmpty();
        }

        taskNotificationDeliveryService.deliver(upcomingReminder.getId(), now);
        taskNotificationDeliveryService.deliver(overdueReminder.getId(), now);
        taskNotificationDeliveryService.deliver(upcomingReminder.getId(), now);
        verify(notificationApi, times(1)).sendUpcomingDeadlineEmail(email(memberId), "Notification team", "Task", upcomingDeadline, tasksLink());
        verify(notificationApi, times(1)).sendOverdueTaskEmail(email(memberId), "Notification team", "Task", overdueDeadline, tasksLink());
        assertThat(reload(upcomingReminder).getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(reload(overdueReminder).getStatus()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void skipsReminderWhenDeadlineChangesAndQueuesAnotherForNewDeadline() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        UUID taskId = createTask(memberId, now.plusSeconds(3600));
        taskReminderService.enqueueReminders(now);
        EmailNotification original = findNotification(taskId, NotificationType.UPCOMING_DEADLINE);

        Instant newDeadline = now.plusSeconds(7200);
        changeDeadline(taskId, newDeadline, false);
        taskNotificationDeliveryService.deliver(original.getId(), now);
        assertThat(reload(original).getStatus()).isEqualTo(NotificationStatus.SKIPPED);

        taskReminderService.enqueueReminders(now);
        EmailNotification updated = notifications(taskId, NotificationType.UPCOMING_DEADLINE).stream()
                .filter(notification -> notification.getDueAt().equals(newDeadline)).findFirst().orElseThrow();
        taskNotificationDeliveryService.deliver(updated.getId(), now);
        verify(notificationApi, times(1)).sendUpcomingDeadlineEmail(email(memberId), "Notification team", "Task", newDeadline, tasksLink());
    }

    @Test
    void retriesTemporaryDeliveryFailureAndStopsAfterMaximumAttempts() {
        UUID taskId = createTask(memberId, null);
        EmailNotification notification = findNotification(taskId, NotificationType.TASK_ASSIGNMENT);
        Instant now = Instant.now().plusSeconds(1);
        EmailDeliveryException failure = new EmailDeliveryException("SMTP unavailable", new IllegalStateException());
        doThrow(failure).when(notificationApi).sendTaskAssignmentEmail(email(memberId), "Notification team", "Task", null, tasksLink());

        taskNotificationDeliveryService.deliver(notification.getId(), now);
        EmailNotification first = reload(notification);
        assertThat(first.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(first.getAttemptCount()).isEqualTo(1);

        taskNotificationDeliveryService.deliver(notification.getId(), now.plusSeconds(1));
        verify(notificationApi, times(1)).sendTaskAssignmentEmail(email(memberId), "Notification team", "Task", null, tasksLink());
        taskNotificationDeliveryService.deliver(notification.getId(), first.getNextAttemptAt());
        taskNotificationDeliveryService.deliver(notification.getId(), reload(notification).getNextAttemptAt());
        EmailNotification failed = reload(notification);
        assertThat(failed.getStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(failed.getAttemptCount()).isEqualTo(3);
        taskNotificationDeliveryService.deliver(notification.getId(), now.plusSeconds(600));
        verify(notificationApi, times(3)).sendTaskAssignmentEmail(email(memberId), "Notification team", "Task", null, tasksLink());
    }

    @Test
    void retriesAndRecordsSuccessfulDeliveryWithoutSendingTwice() {
        UUID taskId = createTask(memberId, null);
        EmailNotification notification = findNotification(taskId, NotificationType.TASK_ASSIGNMENT);
        doThrow(new EmailDeliveryException("SMTP unavailable", new IllegalStateException())).doNothing()
                .when(notificationApi).sendTaskAssignmentEmail(email(memberId), "Notification team", "Task", null, tasksLink());

        deliver(notification);
        Instant retryAt = reload(notification).getNextAttemptAt();
        taskNotificationDeliveryService.deliver(notification.getId(), retryAt);
        taskNotificationDeliveryService.deliver(notification.getId(), retryAt.plusSeconds(60));

        EmailNotification sent = reload(notification);
        assertThat(sent.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(sent.getAttemptCount()).isEqualTo(2);
        assertThat(sent.getSentAt()).isNotNull();
        verify(notificationApi, times(2)).sendTaskAssignmentEmail(email(memberId), "Notification team", "Task", null, tasksLink());
    }

    @Test
    void preventsDuplicateRemindersAndDeliveryWithConcurrentWorkers() throws Exception {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant deadline = now.plusSeconds(3600);
        UUID taskId = createTask(memberId, deadline);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<?> firstScan = executor.submit(() -> taskReminderService.enqueueReminders(now));
            Future<?> secondScan = executor.submit(() -> taskReminderService.enqueueReminders(now));
            firstScan.get(10, TimeUnit.SECONDS);
            secondScan.get(10, TimeUnit.SECONDS);

            EmailNotification reminder = findNotification(taskId, NotificationType.UPCOMING_DEADLINE);
            Future<?> firstDelivery = executor.submit(() -> taskNotificationDeliveryService.deliver(reminder.getId(), now));
            Future<?> secondDelivery = executor.submit(() -> taskNotificationDeliveryService.deliver(reminder.getId(), now));
            firstDelivery.get(10, TimeUnit.SECONDS);
            secondDelivery.get(10, TimeUnit.SECONDS);
            assertThat(reload(reminder).getStatus()).isEqualTo(NotificationStatus.SENT);
        }

        verify(notificationApi, times(1)).sendUpcomingDeadlineEmail(email(memberId), "Notification team", "Task", deadline, tasksLink());
    }

    @Test
    void rollsBackQueuedNotificationWithTaskCreation() {
        UUID taskId = transactionTemplate.execute(status -> {
            UUID id = createTask(memberId, null);
            status.setRollbackOnly();
            return id;
        });

        assertThat(notifications(taskId, NotificationType.TASK_ASSIGNMENT)).isEmpty();
        verifyNoInteractions(notificationApi);
    }

    @Test
    void recordsImmediateEmailSuccessAndFailure() {
        VerificationEmailRequestedEvent event = new VerificationEmailRequestedEvent(memberId, email(memberId), "123456", 10);
        assertThat(event.toString()).doesNotContain("123456", email(memberId));
        eventPublisher.publishEvent(event);
        doThrow(new EmailDeliveryException("SMTP unavailable", new IllegalStateException()))
                .when(notificationApi).sendVerificationEmail(email(memberId), "654321", 10);
        assertThatThrownBy(() -> eventPublisher.publishEvent(new VerificationEmailRequestedEvent(memberId, email(memberId), "654321", 10)))
                .isInstanceOf(EmailDeliveryException.class);

        List<String> statuses = jdbcTemplate.queryForList("SELECT status FROM email_notifications WHERE user_id = ? AND notification_type = 'EMAIL_VERIFICATION'", String.class, memberId);
        assertThat(statuses).containsExactlyInAnyOrder("SENT", "FAILED");
        Integer storedEvents = jdbcTemplate.queryForObject("SELECT count(*) FROM event_publication WHERE event_type LIKE '%VerificationEmailRequestedEvent'", Integer.class);
        assertThat(storedEvents).isZero();
    }

    private UUID createUser() {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO users (id, email, password_hash, email_verified_at) VALUES (?, ?, 'test', now())", id, email(id));
        jdbcTemplate.update("INSERT INTO user_profiles (user_id, first_name, last_name) VALUES (?, 'Test', 'User')", id);
        return id;
    }

    private String email(UUID userId) {
        return userId + "@example.com";
    }

    private UUID createTask(UUID assigneeId, Instant deadline) {
        return taskService.createTask(teamId, ownerId, new CreateTaskRequest("Task", null, null, deadline, assigneeId)).taskId();
    }

    private void changeDeadline(UUID taskId, Instant deadline, boolean clearDeadline) {
        taskService.updateTask(teamId, taskId, ownerId, new UpdateTaskRequest(null, null, null, deadline, clearDeadline));
    }

    private List<EmailNotification> notifications(UUID taskId, NotificationType type) {
        return jdbcTemplate.queryForList("SELECT id FROM email_notifications WHERE task_id = ? AND notification_type = ?", UUID.class, taskId, type.name())
                .stream().map(id -> emailNotificationRepository.findById(id).orElseThrow()).toList();
    }

    private EmailNotification findNotification(UUID taskId, NotificationType type) {
        List<EmailNotification> notifications = notifications(taskId, type);
        assertThat(notifications).hasSize(1);
        return notifications.getFirst();
    }

    private EmailNotification reload(EmailNotification notification) {
        return emailNotificationRepository.findById(notification.getId()).orElseThrow();
    }

    private void deliver(EmailNotification notification) {
        taskNotificationDeliveryService.deliver(notification.getId(), Instant.now().plusSeconds(1));
    }

    private String tasksLink() {
        return "http://localhost:5173/teams/" + teamId + "/tasks";
    }
}
