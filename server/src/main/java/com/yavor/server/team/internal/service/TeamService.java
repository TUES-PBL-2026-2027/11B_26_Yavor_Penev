package com.yavor.server.team.internal.service;

import com.yavor.server.exception.custom.InvalidRequestException;
import com.yavor.server.team.api.TeamApi;
import com.yavor.server.team.api.TeamMemberSummary;
import com.yavor.server.team.api.TeamMetrics;
import com.yavor.server.team.api.TeamMetricsApi;
import com.yavor.server.team.api.TeamRole;
import com.yavor.server.team.api.TeamSummary;
import com.yavor.server.team.event.TeamCreatedEvent;
import com.yavor.server.team.internal.dto.request.CreateTeamRequest;
import com.yavor.server.team.internal.dto.request.UpdateTeamRequest;
import com.yavor.server.team.internal.dto.response.TeamResponse;
import com.yavor.server.team.internal.entity.Team;
import com.yavor.server.team.internal.entity.TeamMember;
import com.yavor.server.team.internal.entity.TeamMemberId;
import com.yavor.server.team.internal.repository.TeamMemberRepository;
import com.yavor.server.team.internal.repository.TeamRepository;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class TeamService implements TeamApi, TeamMetricsApi {

    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final TeamMemberService teamMemberService;
    private final TeamAccessService teamAccessService;
    private final ApplicationEventPublisher eventPublisher;

    public TeamService(TeamRepository teamRepository, TeamMemberRepository teamMemberRepository, TeamMemberService teamMemberService, TeamAccessService teamAccessService, ApplicationEventPublisher eventPublisher) {
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.teamMemberService = teamMemberService;
        this.teamAccessService = teamAccessService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public TeamResponse createTeam(UUID userId, CreateTeamRequest request) {
        Team team = new Team();
        team.setName(request.name().trim());
        team.setDescription(normalizeDescription(request.description()));

        Team savedTeam = teamRepository.save(team);
        TeamMember owner = teamMemberService.addMember(savedTeam, userId, TeamRole.OWNER);
        eventPublisher.publishEvent(new TeamCreatedEvent(savedTeam.getId()));

        return toResponse(savedTeam, owner.getRole());
    }

    @Transactional(readOnly = true)
    public List<TeamResponse> getMyTeams(UUID userId) {
        return teamMemberRepository.findAllByUserId(userId).stream()
                .map(member -> toResponse(member.getTeam(), member.getRole()))
                .toList();
    }

    @Transactional(readOnly = true)
    public TeamResponse getTeam(UUID teamId, UUID userId) {
        TeamMember member = teamAccessService.requireMember(teamId, userId);

        return toResponse(member.getTeam(), member.getRole());
    }

    @Transactional
    public TeamResponse updateTeam(UUID teamId, UUID userId, UpdateTeamRequest request) {
        Team team = teamAccessService.getTeamForUpdate(teamId);
        TeamMember owner = teamAccessService.requireOwner(teamId, userId);

        if (request.name() == null && request.description() == null) {
            throw new InvalidRequestException("At least one team field is required");
        }

        if (request.name() != null) {
            team.setName(request.name().trim());
        }

        if (request.description() != null) {
            team.setDescription(normalizeDescription(request.description()));
        }

        teamRepository.flush();

        return toResponse(team, owner.getRole());
    }

    @Transactional
    public void deleteTeam(UUID teamId, UUID userId) {
        Team team = teamAccessService.getTeamForUpdate(teamId);
        teamAccessService.requireOwner(teamId, userId);

        teamRepository.delete(team);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TeamSummary> findTeamById(UUID teamId) {
        return teamRepository.findById(teamId)
                .map(team -> new TeamSummary(team.getId(), team.getName(), team.getDescription()));
    }

    @Override
    @Transactional(readOnly = true)
    public TeamMetrics getMetrics() {
        return new TeamMetrics(teamRepository.count(), teamMemberRepository.count());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isMember(UUID teamId, UUID userId) {
        return teamMemberRepository.existsById(new TeamMemberId(teamId, userId));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TeamRole> findMemberRole(UUID teamId, UUID userId) {
        return teamMemberRepository.findById(new TeamMemberId(teamId, userId)).map(TeamMember::getRole);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TeamMemberSummary> findMembers(UUID teamId) {
        return teamMemberRepository.findAllByTeamId(teamId).stream()
                .map(member -> new TeamMemberSummary(member.getId().getUserId(), member.getRole(), member.getJoinedAt()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> findTeamIdsByUser(UUID userId) {
        return teamMemberRepository.findAllByUserId(userId).stream()
                .map(member -> member.getId().getTeamId())
                .toList();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockTeamForUpdate(UUID teamId) {
        teamAccessService.getTeamForUpdate(teamId);
    }

    private TeamResponse toResponse(Team team, TeamRole role) {
        return new TeamResponse(team.getId(), team.getName(), team.getDescription(), role, team.getCreatedAt(), team.getUpdatedAt());
    }

    private String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description.trim();
    }
}
