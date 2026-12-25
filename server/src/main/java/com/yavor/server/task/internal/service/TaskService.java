package com.yavor.server.task.internal.service;

import com.yavor.server.exception.custom.AccessDeniedException;
import com.yavor.server.exception.custom.InvalidRequestException;
import com.yavor.server.exception.custom.ResourceNotFoundException;
import com.yavor.server.exception.custom.TaskApprovalRequiredException;
import com.yavor.server.task.api.TaskStatus;
import com.yavor.server.task.event.TaskAssignmentChangedEvent;
import com.yavor.server.task.event.TaskDeadlineChangedEvent;
import com.yavor.server.task.event.TaskDeletedEvent;
import com.yavor.server.task.event.TaskStatusChangedEvent;
import com.yavor.server.task.internal.dto.request.AssignTaskRequest;
import com.yavor.server.task.internal.dto.request.CreateTaskRequest;
import com.yavor.server.task.internal.dto.request.UpdateTaskRequest;
import com.yavor.server.task.internal.dto.request.UpdateTaskStatusRequest;
import com.yavor.server.task.internal.dto.response.TaskResponse;
import com.yavor.server.task.internal.entity.Task;
import com.yavor.server.task.internal.repository.TaskRepository;
import com.yavor.server.team.api.TeamRole;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final TaskAccessService taskAccessService;
    private final KanbanService kanbanService;
    private final TaskQueryService taskQueryService;
    private final ApplicationEventPublisher eventPublisher;

    public TaskService(TaskRepository taskRepository, TaskAccessService taskAccessService, KanbanService kanbanService, TaskQueryService taskQueryService, ApplicationEventPublisher eventPublisher) {
        this.taskRepository = taskRepository;
        this.taskAccessService = taskAccessService;
        this.kanbanService = kanbanService;
        this.taskQueryService = taskQueryService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public TaskResponse createTask(UUID teamId, UUID userId, CreateTaskRequest request) {
        lockForManager(teamId, userId);
        kanbanService.requireEnabled(teamId, TaskStatus.TODO);

        if (request.assigneeUserId() != null) {
            taskAccessService.requireTeamAssignee(teamId, request.assigneeUserId());
        }

        Task task = new Task();
        task.setTeamId(teamId);
        task.setCreatedByUserId(userId);
        task.setTitle(request.title().trim());
        task.setDescription(normalizeDescription(request.description()));
        task.setDueAt(request.dueAt());
        task.setAssigneeUserId(request.assigneeUserId());

        if (request.priority() != null) {
            task.setPriority(request.priority());
        }

        Task savedTask = taskRepository.saveAndFlush(task);

        if (savedTask.getAssigneeUserId() != null) {
            eventPublisher.publishEvent(new TaskAssignmentChangedEvent(savedTask.getId(), teamId, null, savedTask.getAssigneeUserId()));
        }

        return taskQueryService.toResponse(savedTask);
    }

    @Transactional
    public TaskResponse updateTask(UUID teamId, UUID taskId, UUID userId, UpdateTaskRequest request) {
        lockForManager(teamId, userId);
        Task task = getTask(teamId, taskId);
        boolean clearDeadline = Boolean.TRUE.equals(request.clearDeadline());

        if (clearDeadline && request.dueAt() != null) {
            throw new InvalidRequestException("Cannot set and clear the deadline at the same time");
        }

        if (request.title() == null && request.description() == null && request.priority() == null && request.dueAt() == null && !clearDeadline) {
            throw new InvalidRequestException("At least one task field is required");
        }

        if (request.title() != null) {
            task.setTitle(request.title().trim());
        }

        if (request.description() != null) {
            task.setDescription(normalizeDescription(request.description()));
        }

        if (request.priority() != null) {
            task.setPriority(request.priority());
        }

        if (clearDeadline || request.dueAt() != null) {
            changeDeadline(task, request.dueAt());
        }

        taskRepository.flush();
        return taskQueryService.toResponse(task);
    }

    @Transactional
    public TaskResponse assignTask(UUID teamId, UUID taskId, UUID userId, AssignTaskRequest request) {
        lockForManager(teamId, userId);
        Task task = getTask(teamId, taskId);
        taskAccessService.requireTeamAssignee(teamId, request.assigneeUserId());

        changeAssignee(task, request.assigneeUserId());
        taskRepository.flush();
        return taskQueryService.toResponse(task);
    }

    @Transactional
    public void unassignTask(UUID teamId, UUID taskId, UUID userId) {
        lockForManager(teamId, userId);
        Task task = getTask(teamId, taskId);
        changeAssignee(task, null);
    }

    @Transactional
    public TaskResponse updateTaskStatus(UUID teamId, UUID taskId, UUID userId, UpdateTaskStatusRequest request) {
        return updateStatus(teamId, taskId, userId, request.status());
    }

    @Transactional
    public TaskResponse approveTask(UUID teamId, UUID taskId, UUID userId) {
        return updateStatus(teamId, taskId, userId, TaskStatus.APPROVED);
    }

    @Transactional
    public void deleteTask(UUID teamId, UUID taskId, UUID userId) {
        lockForManager(teamId, userId);
        Task task = getTask(teamId, taskId);
        taskRepository.delete(task);
        eventPublisher.publishEvent(new TaskDeletedEvent(taskId, teamId));
    }

    void unassignMemberTasks(UUID teamId, UUID userId) {
        for (Task task : taskRepository.findAllByTeamIdAndAssigneeUserId(teamId, userId)) {
            changeAssignee(task, null);
        }
    }

    private TaskResponse updateStatus(UUID teamId, UUID taskId, UUID userId, TaskStatus status) {
        taskAccessService.lockTeamForUpdate(teamId);
        TeamRole role = taskAccessService.requireMember(teamId, userId);
        Task task = getTask(teamId, taskId);

        if (role == TeamRole.MEMBER && !userId.equals(task.getAssigneeUserId())) {
            throw new AccessDeniedException("Members can change the status of their assigned tasks only");
        }

        if (status == TaskStatus.APPROVED && role == TeamRole.MEMBER) {
            throw new AccessDeniedException("Only the team owner and managers can approve tasks");
        }

        kanbanService.requireEnabled(teamId, status);
        TaskStatus previousStatus = task.getStatus();

        if (previousStatus == status) {
            return taskQueryService.toResponse(task);
        }

        if (status == TaskStatus.APPROVED && previousStatus != TaskStatus.IN_REVIEW) {
            throw new InvalidRequestException("The task must be in IN_REVIEW before it can be approved");
        }

        // A task must pass through APPROVED before DONE when approval is enabled.
        if (status == TaskStatus.DONE && kanbanService.isEnabled(teamId, TaskStatus.APPROVED) && previousStatus != TaskStatus.APPROVED) {
            throw new TaskApprovalRequiredException("The task must be approved before it can be completed");
        }

        task.setStatus(status);
        taskRepository.flush();
        eventPublisher.publishEvent(new TaskStatusChangedEvent(taskId, teamId, previousStatus, status));

        return taskQueryService.toResponse(task);
    }

    private void changeAssignee(Task task, UUID assigneeUserId) {
        UUID previousAssignee = task.getAssigneeUserId();

        if (!Objects.equals(previousAssignee, assigneeUserId)) {
            task.setAssigneeUserId(assigneeUserId);
            eventPublisher.publishEvent(new TaskAssignmentChangedEvent(task.getId(), task.getTeamId(), previousAssignee, assigneeUserId));
        }
    }

    private void changeDeadline(Task task, Instant dueAt) {
        Instant previousDueAt = task.getDueAt();

        if (!Objects.equals(previousDueAt, dueAt)) {
            task.setDueAt(dueAt);
            eventPublisher.publishEvent(new TaskDeadlineChangedEvent(task.getId(), task.getTeamId(), task.getAssigneeUserId(), previousDueAt, dueAt));
        }
    }

    private void lockForManager(UUID teamId, UUID userId) {
        taskAccessService.lockTeamForUpdate(teamId);
        taskAccessService.requireTaskManager(teamId, userId);
    }

    private Task getTask(UUID teamId, UUID taskId) {
        return taskRepository.findByIdAndTeamId(taskId, teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
    }

    private String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description.trim();
    }
}
