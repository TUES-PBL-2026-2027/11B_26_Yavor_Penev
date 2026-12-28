package com.yavor.server.task.internal.service;

import com.yavor.server.auth.api.AuthApi;
import com.yavor.server.auth.api.UserSummary;
import com.yavor.server.exception.custom.InvalidRequestException;
import com.yavor.server.exception.custom.ResourceNotFoundException;
import com.yavor.server.task.api.TaskApi;
import com.yavor.server.task.api.TaskMetrics;
import com.yavor.server.task.api.TaskMetricsApi;
import com.yavor.server.task.api.TaskStatus;
import com.yavor.server.task.api.TaskSummary;
import com.yavor.server.task.internal.dto.request.TaskFilterRequest;
import com.yavor.server.task.internal.dto.response.TaskPageResponse;
import com.yavor.server.task.internal.dto.response.TaskResponse;
import com.yavor.server.task.internal.dto.response.TeamTaskStatistics;
import com.yavor.server.task.internal.entity.Task;
import com.yavor.server.task.internal.repository.TaskRepository;
import com.yavor.server.task.internal.repository.TaskSpecifications;
import com.yavor.server.team.api.TeamApi;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TaskQueryService implements TaskApi, TaskMetricsApi {

    private final TaskRepository taskRepository;
    private final TaskAccessService taskAccessService;
    private final TeamApi teamApi;
    private final AuthApi authApi;

    public TaskQueryService(TaskRepository taskRepository, TaskAccessService taskAccessService, TeamApi teamApi, AuthApi authApi) {
        this.taskRepository = taskRepository;
        this.taskAccessService = taskAccessService;
        this.teamApi = teamApi;
        this.authApi = authApi;
    }

    @Transactional(readOnly = true)
    public TaskResponse getTask(UUID teamId, UUID taskId, UUID userId) {
        taskAccessService.requireMember(teamId, userId);
        Task task = taskRepository.findByIdAndTeamId(taskId, teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        return toResponse(task);
    }

    @Transactional(readOnly = true)
    public TeamTaskStatistics getTeamStatistics(UUID teamId, UUID userId) {
        taskAccessService.requireMember(teamId, userId);
        var counts = taskRepository.summarizeTeam(teamId).stream()
                .map(row -> new TeamTaskStatistics.StatusCount(row.getAssigneeUserId(), row.getStatus(), row.getTaskCount()))
                .toList();
        long total = counts.stream().mapToLong(TeamTaskStatistics.StatusCount::count).sum();
        long completed = counts.stream().filter(row -> row.status() == TaskStatus.DONE)
                .mapToLong(TeamTaskStatistics.StatusCount::count).sum();
        long overdue = taskRepository.countByTeamIdAndDueAtBeforeAndStatusNot(teamId, Instant.now(), TaskStatus.DONE);
        return new TeamTaskStatistics(total, completed, overdue, counts);
    }

    @Transactional(readOnly = true)
    public TaskPageResponse getTeamTasks(UUID teamId, UUID userId, TaskFilterRequest filters) {
        taskAccessService.requireMember(teamId, userId);
        return findTasks(List.of(teamId), filters.assigneeUserId(), filters);
    }

    @Transactional(readOnly = true)
    public TaskPageResponse getPersonalTasks(UUID userId, UUID teamId, TaskFilterRequest filters) {
        if ((filters.assigneeUserId() != null && !filters.assigneeUserId().equals(userId)) || Boolean.TRUE.equals(filters.unassigned())) {
            throw new InvalidRequestException("Personal tasks must be assigned to the current user");
        }

        List<UUID> teamIds;

        if (teamId != null) {
            taskAccessService.requireMember(teamId, userId);
            teamIds = List.of(teamId);
        } else {
            teamIds = teamApi.findTeamIdsByUser(userId);
        }

        return findTasks(teamIds, userId, filters);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TaskSummary> findTaskById(UUID taskId) {
        return taskRepository.findById(taskId).map(this::toSummary);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskSummary> findAssignedTasksDueBetween(Instant from, Instant to) {
        return taskRepository.findAssignedTasksDueBetween(from, to, TaskStatus.DONE).stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TaskSummary> findOverdueAssignedTasks(Instant now) {
        return taskRepository.findOverdueAssignedTasks(now, TaskStatus.DONE).stream()
                .map(this::toSummary)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TaskMetrics getMetrics(Instant now) {
        return new TaskMetrics(taskRepository.count(), taskRepository.countByStatusNot(TaskStatus.DONE),
                taskRepository.countByStatus(TaskStatus.DONE), taskRepository.countByDueAtBeforeAndStatusNot(now, TaskStatus.DONE));
    }

    TaskResponse toResponse(Task task) {
        return toResponses(List.of(task), Instant.now()).getFirst();
    }

    private TaskPageResponse findTasks(List<UUID> teamIds, UUID assigneeUserId, TaskFilterRequest filters) {
        if (filters.dueFrom() != null && filters.dueTo() != null && filters.dueFrom().isAfter(filters.dueTo())) {
            throw new InvalidRequestException("The start of the deadline range must be before its end");
        }

        if (assigneeUserId != null && Boolean.TRUE.equals(filters.unassigned())) {
            throw new InvalidRequestException("Cannot filter by an assignee and unassigned tasks together");
        }

        int page = filters.page() == null ? 0 : filters.page();
        int size = filters.size() == null ? 50 : filters.size();

        if (teamIds.isEmpty()) {
            return new TaskPageResponse(List.of(), page, size, 0, 0);
        }

        Instant now = Instant.now();
        Page<Task> tasks = taskRepository.findAll(TaskSpecifications.filter(teamIds, assigneeUserId, filters, now), PageRequest.of(page, size));

        return new TaskPageResponse(toResponses(tasks.getContent(), now), page, size, tasks.getTotalElements(), tasks.getTotalPages());
    }

    private List<TaskResponse> toResponses(List<Task> tasks, Instant now) {
        Set<UUID> userIds = new HashSet<>();

        for (Task task : tasks) {
            userIds.add(task.getCreatedByUserId());

            if (task.getAssigneeUserId() != null) {
                userIds.add(task.getAssigneeUserId());
            }
        }

        Map<UUID, UserSummary> users = authApi.findUsersByIds(userIds).stream()
                .collect(Collectors.toMap(UserSummary::userId, Function.identity()));

        return tasks.stream().map(task -> new TaskResponse(
                task.getId(),
                task.getTeamId(),
                task.getCreatedByUserId(),
                fullName(users.get(task.getCreatedByUserId())),
                task.getAssigneeUserId(),
                fullName(users.get(task.getAssigneeUserId())),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getDueAt(),
                task.getDueAt() != null && task.getDueAt().isBefore(now) && task.getStatus() != TaskStatus.DONE,
                task.getCreatedAt(),
                task.getUpdatedAt()
        )).toList();
    }

    private TaskSummary toSummary(Task task) {
        return new TaskSummary(task.getId(), task.getTeamId(), task.getCreatedByUserId(), task.getAssigneeUserId(),
                task.getTitle(), task.getStatus(), task.getPriority(), task.getDueAt(), task.getUpdatedAt());
    }

    private String fullName(UserSummary user) {
        return user == null ? null : user.firstName() + " " + user.lastName();
    }
}
