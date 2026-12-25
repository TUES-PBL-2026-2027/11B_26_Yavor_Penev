package com.yavor.server.team.internal.controller;

import com.yavor.server.team.internal.dto.request.CreateTeamInvitationRequest;
import com.yavor.server.team.internal.dto.request.ResolveInvitationRequest;
import com.yavor.server.team.internal.dto.response.TeamInvitationResponse;
import com.yavor.server.team.internal.service.TeamInvitationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Team")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1")
public class TeamInvitationController {

    private final TeamInvitationService teamInvitationService;

    public TeamInvitationController(TeamInvitationService teamInvitationService) {
        this.teamInvitationService = teamInvitationService;
    }

    @Operation(summary = "Invites an active, verified registered user by email", description = "Required permission: OWNER.")
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @PostMapping("/teams/{teamId}/invitations")
    public ResponseEntity<TeamInvitationResponse> createInvitation(
            @PathVariable UUID teamId,
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody CreateTeamInvitationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(teamInvitationService.createInvitation(teamId, userId, request));
    }

    @Operation(summary = "Lists invitations sent for the team", description = "Required permission: OWNER.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping("/teams/{teamId}/invitations")
    public ResponseEntity<List<TeamInvitationResponse>> getSentInvitations(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamInvitationService.getSentInvitations(teamId, userId));
    }

    @Operation(summary = "Cancels a pending team invitation", description = "Required permission: OWNER.")
    @ApiResponse(responseCode = "204", description = "No Content", content = @Content)
    @DeleteMapping("/teams/{teamId}/invitations/{invitationId}")
    public ResponseEntity<Void> cancelInvitation(@PathVariable UUID teamId, @PathVariable UUID invitationId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        teamInvitationService.cancelInvitation(teamId, invitationId, userId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @Operation(summary = "Lists invitations received by the current user")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping("/team-invitations")
    public ResponseEntity<List<TeamInvitationResponse>> getReceivedInvitations(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamInvitationService.getReceivedInvitations(userId));
    }

    @Operation(summary = "Resolves an invitation using the token from its email", description = "Required permission: Invitation recipient.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PostMapping("/team-invitations/resolve")
    public ResponseEntity<TeamInvitationResponse> resolveInvitation(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @Valid @RequestBody ResolveInvitationRequest request) {
        return ResponseEntity.status(HttpStatus.OK)
                .cacheControl(CacheControl.noStore())
                .body(teamInvitationService.resolveInvitation(userId, request));
    }

    @Operation(summary = "Accepts a pending invitation and joins the team as MEMBER", description = "Required permission: Invitation recipient.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PostMapping("/team-invitations/{invitationId}/accept")
    public ResponseEntity<TeamInvitationResponse> acceptInvitation(@PathVariable UUID invitationId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamInvitationService.acceptInvitation(invitationId, userId));
    }

    @Operation(summary = "Rejects a pending invitation", description = "Required permission: Invitation recipient.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PostMapping("/team-invitations/{invitationId}/reject")
    public ResponseEntity<TeamInvitationResponse> rejectInvitation(@PathVariable UUID invitationId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamInvitationService.rejectInvitation(invitationId, userId));
    }
}
