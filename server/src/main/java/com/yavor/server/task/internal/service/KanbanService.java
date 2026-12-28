package com.yavor.server.task.internal.service;

import com.yavor.server.exception.custom.InvalidRequestException;
import com.yavor.server.exception.custom.TaskStatusInUseException;
import com.yavor.server.task.api.TaskStatus;
import com.yavor.server.task.internal.dto.request.ConfigureKanbanRequest;
import com.yavor.server.task.internal.dto.response.KanbanResponse;
import com.yavor.server.task.internal.entity.TeamTaskStatus;
import com.yavor.server.task.internal.entity.TeamTaskStatusId;
import com.yavor.server.task.internal.repository.TaskRepository;
import com.yavor.server.task.internal.repository.TeamTaskStatusRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class KanbanService {

    private static final List<TaskStatus> DEFAULT_STATUSES = List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.DONE);

    private final TeamTaskStatusRepository teamTaskStatusRepository;
    private final TaskRepository taskRepository;
    private final TaskAccessService taskAccessService;

    public KanbanService(TeamTaskStatusRepository teamTaskStatusRepository, TaskRepository taskRepository, TaskAccessService taskAccessService) {
        this.teamTaskStatusRepository = teamTaskStatusRepository;
        this.taskRepository = taskRepository;
        this.taskAccessService = taskAccessService;
    }

    void initializeStatuses(UUID teamId) {
        if (teamTaskStatusRepository.findAllByTeamId(teamId).isEmpty()) {
            teamTaskStatusRepository.saveAll(DEFAULT_STATUSES.stream()
                    .map(status -> createStatus(teamId, status))
                    .toList());
        }
    }

    @Transactional(readOnly = true)
    public KanbanResponse getStatuses(UUID teamId, UUID userId) {
        taskAccessService.requireMember(teamId, userId);
        return toResponse(teamId, getEnabledStatuses(teamId));
    }

    @Transactional
    public KanbanResponse configureStatuses(UUID teamId, UUID userId, ConfigureKanbanRequest request) {
        taskAccessService.lockTeamForUpdate(teamId);
        taskAccessService.requireOwner(teamId, userId);

        Set<TaskStatus> selectedStatuses = EnumSet.copyOf(request.statuses());

        if (selectedStatuses.size() != request.statuses().size()) {
            throw new InvalidRequestException("Kanban statuses must be unique");
        }

        if (!selectedStatuses.contains(TaskStatus.TODO) || !selectedStatuses.contains(TaskStatus.DONE)) {
            throw new InvalidRequestException("TODO and DONE are mandatory Kanban statuses");
        }

        if (selectedStatuses.contains(TaskStatus.APPROVED) && !selectedStatuses.contains(TaskStatus.IN_REVIEW)) {
            throw new InvalidRequestException("IN_REVIEW must be enabled when APPROVED is enabled");
        }

        List<TeamTaskStatus> existingStatuses = teamTaskStatusRepository.findAllByTeamId(teamId);
        Set<TaskStatus> enabledStatuses = EnumSet.noneOf(TaskStatus.class);

        for (TeamTaskStatus existing : existingStatuses) {
            TaskStatus status = existing.getId().getStatus();
            enabledStatuses.add(status);

            if (!selectedStatuses.contains(status) && taskRepository.existsByTeamIdAndStatus(teamId, status)) {
                throw new TaskStatusInUseException("Move all tasks from " + status + " before disabling this status");
            }
        }

        teamTaskStatusRepository.deleteAll(existingStatuses.stream()
                .filter(existing -> !selectedStatuses.contains(existing.getId().getStatus()))
                .toList());
        teamTaskStatusRepository.saveAll(selectedStatuses.stream()
                .filter(status -> !enabledStatuses.contains(status))
                .map(status -> createStatus(teamId, status))
                .toList());

        return toResponse(teamId, selectedStatuses);
    }

    boolean isEnabled(UUID teamId, TaskStatus status) {
        return teamTaskStatusRepository.existsById(new TeamTaskStatusId(teamId, status));
    }

    void requireEnabled(UUID teamId, TaskStatus status) {
        if (!isEnabled(teamId, status)) {
            throw new InvalidRequestException("Status " + status + " is not enabled for this team");
        }
    }

    private Set<TaskStatus> getEnabledStatuses(UUID teamId) {
        Set<TaskStatus> statuses = EnumSet.noneOf(TaskStatus.class);
        teamTaskStatusRepository.findAllByTeamId(teamId).forEach(status -> statuses.add(status.getId().getStatus()));
        return statuses;
    }

    private TeamTaskStatus createStatus(UUID teamId, TaskStatus status) {
        TeamTaskStatus teamTaskStatus = new TeamTaskStatus();
        teamTaskStatus.setId(new TeamTaskStatusId(teamId, status));
        return teamTaskStatus;
    }

    private KanbanResponse toResponse(UUID teamId, Set<TaskStatus> enabledStatuses) {
        return new KanbanResponse(teamId, List.copyOf(enabledStatuses), List.of(TaskStatus.values()));
    }
}
