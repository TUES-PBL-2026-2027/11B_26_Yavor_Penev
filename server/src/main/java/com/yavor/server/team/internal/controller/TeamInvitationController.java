package com.yavor.server.team.internal.controller;

import com.yavor.server.team.internal.dto.request.CreateTeamInvitationRequest;
import com.yavor.server.team.internal.dto.request.ResolveInvitationRequest;
import com.yavor.server.team.internal.dto.response.TeamInvitationResponse;
import com.yavor.server.team.internal.service.TeamInvitationService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class TeamInvitationController {

    private final TeamInvitationService teamInvitationService;

    public TeamInvitationController(TeamInvitationService teamInvitationService) {
        this.teamInvitationService = teamInvitationService;
    }

    @PostMapping("/teams/{teamId}/invitations")
    public ResponseEntity<TeamInvitationResponse> createInvitation(
            @PathVariable UUID teamId,
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody CreateTeamInvitationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(teamInvitationService.createInvitation(teamId, userId, request));
    }

    @GetMapping("/teams/{teamId}/invitations")
    public ResponseEntity<List<TeamInvitationResponse>> getSentInvitations(@PathVariable UUID teamId, @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamInvitationService.getSentInvitations(teamId, userId));
    }

    @DeleteMapping("/teams/{teamId}/invitations/{invitationId}")
    public ResponseEntity<Void> cancelInvitation(@PathVariable UUID teamId, @PathVariable UUID invitationId, @AuthenticationPrincipal UUID userId) {
        teamInvitationService.cancelInvitation(teamId, invitationId, userId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @GetMapping("/team-invitations")
    public ResponseEntity<List<TeamInvitationResponse>> getReceivedInvitations(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamInvitationService.getReceivedInvitations(userId));
    }

    @PostMapping("/team-invitations/resolve")
    public ResponseEntity<TeamInvitationResponse> resolveInvitation(@AuthenticationPrincipal UUID userId, @Valid @RequestBody ResolveInvitationRequest request) {
        return ResponseEntity.status(HttpStatus.OK)
                .cacheControl(CacheControl.noStore())
                .body(teamInvitationService.resolveInvitation(userId, request));
    }

    @PostMapping("/team-invitations/{invitationId}/accept")
    public ResponseEntity<TeamInvitationResponse> acceptInvitation(@PathVariable UUID invitationId, @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamInvitationService.acceptInvitation(invitationId, userId));
    }

    @PostMapping("/team-invitations/{invitationId}/reject")
    public ResponseEntity<TeamInvitationResponse> rejectInvitation(@PathVariable UUID invitationId, @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamInvitationService.rejectInvitation(invitationId, userId));
    }
}
