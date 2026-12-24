package com.yavor.server.team.internal.controller;

import com.yavor.server.team.internal.dto.request.CreateTeamRequest;
import com.yavor.server.team.internal.dto.request.UpdateTeamRequest;
import com.yavor.server.team.internal.dto.response.TeamResponse;
import com.yavor.server.team.internal.service.TeamService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams")
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @PostMapping
    public ResponseEntity<TeamResponse> createTeam(@AuthenticationPrincipal UUID userId, @Valid @RequestBody CreateTeamRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(teamService.createTeam(userId, request));
    }

    @GetMapping
    public ResponseEntity<List<TeamResponse>> getMyTeams(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamService.getMyTeams(userId));
    }

    @GetMapping("/{teamId}")
    public ResponseEntity<TeamResponse> getTeam(@PathVariable UUID teamId, @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamService.getTeam(teamId, userId));
    }

    @PatchMapping("/{teamId}")
    public ResponseEntity<TeamResponse> updateTeam(@PathVariable UUID teamId, @AuthenticationPrincipal UUID userId, @Valid @RequestBody UpdateTeamRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(teamService.updateTeam(teamId, userId, request));
    }

    @DeleteMapping("/{teamId}")
    public ResponseEntity<Void> deleteTeam(@PathVariable UUID teamId, @AuthenticationPrincipal UUID userId) {
        teamService.deleteTeam(teamId, userId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
