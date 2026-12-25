package com.yavor.server.task.internal.service;

import com.yavor.server.exception.custom.AccessDeniedException;
import com.yavor.server.exception.custom.InvalidRequestException;
import com.yavor.server.exception.custom.ResourceNotFoundException;
import com.yavor.server.team.api.TeamApi;
import com.yavor.server.team.api.TeamRole;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class TaskAccessService {

    private final TeamApi teamApi;

    public TaskAccessService(TeamApi teamApi) {
        this.teamApi = teamApi;
    }

    public void lockTeamForUpdate(UUID teamId) {
        teamApi.lockTeamForUpdate(teamId);
    }

    public TeamRole requireMember(UUID teamId, UUID userId) {
        return teamApi.findMemberRole(teamId, userId).orElseThrow(() -> {
            if (teamApi.findTeamById(teamId).isEmpty()) {
                return new ResourceNotFoundException("Team not found");
            }

            return new AccessDeniedException("You are not a member of this team");
        });
    }

    public void requireTaskManager(UUID teamId, UUID userId) {
        TeamRole role = requireMember(teamId, userId);

        if (role != TeamRole.OWNER && role != TeamRole.MANAGER) {
            throw new AccessDeniedException("Only the team owner and managers can perform this action");
        }
    }

    public void requireOwner(UUID teamId, UUID userId) {
        if (requireMember(teamId, userId) != TeamRole.OWNER) {
            throw new AccessDeniedException("Only the team owner can configure Kanban statuses");
        }
    }

    public void requireTeamAssignee(UUID teamId, UUID assigneeUserId) {
        if (!teamApi.isMember(teamId, assigneeUserId)) {
            throw new InvalidRequestException("The assignee must be a member of this team");
        }
    }
}
