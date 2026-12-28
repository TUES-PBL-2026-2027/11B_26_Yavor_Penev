package com.yavor.server.team.internal.service;

import com.yavor.server.exception.custom.AccessDeniedException;
import com.yavor.server.exception.custom.ResourceNotFoundException;
import com.yavor.server.team.api.TeamRole;
import com.yavor.server.team.internal.entity.Team;
import com.yavor.server.team.internal.entity.TeamMember;
import com.yavor.server.team.internal.entity.TeamMemberId;
import com.yavor.server.team.internal.repository.TeamMemberRepository;
import com.yavor.server.team.internal.repository.TeamRepository;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class TeamAccessService {

    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;

    public TeamAccessService(TeamRepository teamRepository, TeamMemberRepository teamMemberRepository) {
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
    }

    public Team getTeamForUpdate(UUID teamId) {
        return teamRepository.findByIdForUpdate(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
    }

    public TeamMember requireMember(UUID teamId, UUID userId) {
        return teamMemberRepository.findById(new TeamMemberId(teamId, userId))
                .orElseThrow(() -> {
                    if (!teamRepository.existsById(teamId)) {
                        return new ResourceNotFoundException("Team not found");
                    }

                    return new AccessDeniedException("You are not a member of this team");
                });
    }

    public TeamMember requireOwner(UUID teamId, UUID userId) {
        TeamMember member = requireMember(teamId, userId);

        if (member.getRole() != TeamRole.OWNER) {
            throw new AccessDeniedException("Only the team owner can perform this action");
        }

        return member;
    }
}
