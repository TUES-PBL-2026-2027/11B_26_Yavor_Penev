package com.yavor.server.team.internal.controller;

import com.yavor.server.team.internal.dto.request.CreateTeamRequest;
import com.yavor.server.team.internal.dto.request.UpdateTeamRequest;
import com.yavor.server.team.internal.dto.response.TeamResponse;
import com.yavor.server.team.internal.service.TeamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Team")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/teams")
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @Operation(summary = "Creates a team and assigns the caller as OWNER")
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @PostMapping
    public ResponseEntity<TeamResponse> createTeam(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @Valid @RequestBody CreateTeamRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(teamService.createTeam(userId, request));
    }

    @Operation(summary = "Lists teams the current user belongs to")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping
    public ResponseEntity<List<TeamResponse>> getMyTeams(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamService.getMyTeams(userId));
    }

    @Operation(summary = "Returns a team and the caller's role", description = "Required permission: OWNER, MANAGER, MEMBER.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping("/{teamId}")
    public ResponseEntity<TeamResponse> getTeam(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamService.getTeam(teamId, userId));
    }

    @Operation(summary = "Updates the team name or description", description = "Required permission: OWNER. At least one field is required.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PatchMapping("/{teamId}")
    public ResponseEntity<TeamResponse> updateTeam(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @Valid @RequestBody UpdateTeamRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(teamService.updateTeam(teamId, userId, request));
    }

    @Operation(summary = "Deletes a team", description = "Required permission: OWNER.")
    @ApiResponse(responseCode = "204", description = "No Content", content = @Content)
    @DeleteMapping("/{teamId}")
    public ResponseEntity<Void> deleteTeam(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        teamService.deleteTeam(teamId, userId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
