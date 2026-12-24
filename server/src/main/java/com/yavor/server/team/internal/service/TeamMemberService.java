package com.yavor.server.team.internal.service;

import com.yavor.server.auth.api.AuthApi;
import com.yavor.server.auth.api.ProfilePicture;
import com.yavor.server.auth.api.UserSummary;
import com.yavor.server.exception.custom.AccessDeniedException;
import com.yavor.server.exception.custom.DuplicateResourceException;
import com.yavor.server.exception.custom.InvalidRequestException;
import com.yavor.server.exception.custom.ResourceNotFoundException;
import com.yavor.server.team.api.TeamRole;
import com.yavor.server.team.event.TeamMemberRemovedEvent;
import com.yavor.server.team.internal.dto.request.UpdateMemberRoleRequest;
import com.yavor.server.team.internal.dto.response.TeamMemberResponse;
import com.yavor.server.team.internal.entity.Team;
import com.yavor.server.team.internal.entity.TeamMember;
import com.yavor.server.team.internal.entity.TeamMemberId;
import com.yavor.server.team.internal.repository.TeamMemberRepository;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TeamMemberService {

    private final TeamMemberRepository teamMemberRepository;
    private final TeamAccessService teamAccessService;
    private final AuthApi authApi;
    private final ApplicationEventPublisher eventPublisher;

    public TeamMemberService(TeamMemberRepository teamMemberRepository, TeamAccessService teamAccessService, AuthApi authApi, ApplicationEventPublisher eventPublisher) {
        this.teamMemberRepository = teamMemberRepository;
        this.teamAccessService = teamAccessService;
        this.authApi = authApi;
        this.eventPublisher = eventPublisher;
    }

    TeamMember addMember(Team team, UUID userId, TeamRole role) {
        TeamMemberId memberId = new TeamMemberId(team.getId(), userId);

        if (teamMemberRepository.existsById(memberId)) {
            throw new DuplicateResourceException("User is already a team member");
        }

        TeamMember member = new TeamMember();
        member.setId(memberId);
        member.setTeam(team);
        member.setRole(role);

        return teamMemberRepository.save(member);
    }

    @Transactional(readOnly = true)
    public List<TeamMemberResponse> getMembers(UUID teamId, UUID userId) {
        teamAccessService.requireMember(teamId, userId);
        List<TeamMember> members = teamMemberRepository.findAllByTeamId(teamId);
        List<UUID> userIds = members.stream().map(member -> member.getId().getUserId()).toList();
        Map<UUID, UserSummary> users = authApi.findUsersByIds(userIds).stream()
                .collect(Collectors.toMap(UserSummary::userId, Function.identity()));

        return members.stream()
                .map(member -> toResponse(member, users.get(member.getId().getUserId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public TeamMemberResponse getMemberProfile(UUID teamId, UUID userId, UUID targetUserId) {
        teamAccessService.requireMember(teamId, userId);
        TeamMember member = getMember(teamId, targetUserId);

        return toResponse(member, authApi.findUserById(targetUserId).orElseThrow(() ->
                new ResourceNotFoundException("User profile not found")));
    }

    @Transactional
    public ProfilePicture getMemberAvatar(UUID teamId, UUID userId, UUID targetUserId) {
        teamAccessService.requireMember(teamId, userId);
        getMember(teamId, targetUserId);

        return authApi.getProfilePicture(targetUserId);
    }

    @Transactional
    public TeamMemberResponse updateMemberRole(UUID teamId, UUID userId, UUID targetUserId, UpdateMemberRoleRequest request) {
        teamAccessService.getTeamForUpdate(teamId);
        teamAccessService.requireOwner(teamId, userId);
        TeamMember member = getMember(teamId, targetUserId);

        if (member.getRole() == TeamRole.OWNER) {
            throw new AccessDeniedException("The team owner's role cannot be changed");
        }

        if (request.role() == TeamRole.OWNER) {
            throw new InvalidRequestException("Only MANAGER and MEMBER roles can be assigned");
        }

        member.setRole(request.role());

        return toResponse(member, authApi.findUserById(targetUserId).orElseThrow(() ->
                new ResourceNotFoundException("User profile not found")));
    }

    @Transactional
    public void removeMember(UUID teamId, UUID userId, UUID targetUserId) {
        teamAccessService.getTeamForUpdate(teamId);
        teamAccessService.requireOwner(teamId, userId);
        TeamMember member = getMember(teamId, targetUserId);

        if (member.getRole() == TeamRole.OWNER) {
            throw new AccessDeniedException("The team owner cannot be removed");
        }

        teamMemberRepository.delete(member);
        eventPublisher.publishEvent(new TeamMemberRemovedEvent(teamId, targetUserId));
    }

    @Transactional
    public void leaveTeam(UUID teamId, UUID userId) {
        teamAccessService.getTeamForUpdate(teamId);
        TeamMember member = teamAccessService.requireMember(teamId, userId);

        if (member.getRole() == TeamRole.OWNER) {
            throw new AccessDeniedException("The team owner cannot leave the team");
        }

        teamMemberRepository.delete(member);
        eventPublisher.publishEvent(new TeamMemberRemovedEvent(teamId, userId));
    }

    private TeamMember getMember(UUID teamId, UUID userId) {
        return teamMemberRepository.findById(new TeamMemberId(teamId, userId))
                .orElseThrow(() -> new ResourceNotFoundException("Team member not found"));
    }

    private TeamMemberResponse toResponse(TeamMember member, UserSummary user) {
        if (user == null) {
            throw new ResourceNotFoundException("User profile not found");
        }

        return new TeamMemberResponse(
                user.userId(),
                user.firstName(),
                user.lastName(),
                user.email(),
                member.getRole(),
                user.active(),
                "/api/v1/teams/" + member.getId().getTeamId() + "/members/" + user.userId() + "/avatar",
                user.customAvatar(),
                member.getJoinedAt()
        );
    }
}
