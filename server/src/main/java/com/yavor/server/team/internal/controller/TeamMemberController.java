package com.yavor.server.team.internal.controller;

import com.yavor.server.auth.api.ProfilePicture;
import com.yavor.server.team.internal.dto.request.UpdateMemberRoleRequest;
import com.yavor.server.team.internal.dto.response.TeamMemberResponse;
import com.yavor.server.team.internal.service.TeamMemberService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams/{teamId}")
public class TeamMemberController {

    private final TeamMemberService teamMemberService;

    public TeamMemberController(TeamMemberService teamMemberService) {
        this.teamMemberService = teamMemberService;
    }

    @GetMapping("/members")
    public ResponseEntity<List<TeamMemberResponse>> getMembers(@PathVariable UUID teamId, @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamMemberService.getMembers(teamId, userId));
    }

    @GetMapping("/members/{targetUserId}/profile")
    public ResponseEntity<TeamMemberResponse> getMemberProfile(@PathVariable UUID teamId, @AuthenticationPrincipal UUID userId, @PathVariable UUID targetUserId) {
        return ResponseEntity.status(HttpStatus.OK)
                .cacheControl(CacheControl.noStore())
                .body(teamMemberService.getMemberProfile(teamId, userId, targetUserId));
    }

    @GetMapping("/members/{targetUserId}/avatar")
    public ResponseEntity<byte[]> getMemberAvatar(@PathVariable UUID teamId, @AuthenticationPrincipal UUID userId, @PathVariable UUID targetUserId) {
        ProfilePicture picture = teamMemberService.getMemberAvatar(teamId, userId, targetUserId);

        return ResponseEntity.status(HttpStatus.OK)
                .contentType(MediaType.parseMediaType(picture.contentType()))
                .cacheControl(CacheControl.noStore())
                .body(picture.content());
    }

    @PatchMapping("/members/{targetUserId}/role")
    public ResponseEntity<TeamMemberResponse> updateMemberRole(
            @PathVariable UUID teamId,
            @AuthenticationPrincipal UUID userId,
            @PathVariable UUID targetUserId,
            @Valid @RequestBody UpdateMemberRoleRequest request
    ) {
        return ResponseEntity.status(HttpStatus.OK).body(teamMemberService.updateMemberRole(teamId, userId, targetUserId, request));
    }

    @DeleteMapping("/members/{targetUserId}")
    public ResponseEntity<Void> removeMember(@PathVariable UUID teamId, @AuthenticationPrincipal UUID userId, @PathVariable UUID targetUserId) {
        teamMemberService.removeMember(teamId, userId, targetUserId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @PostMapping("/leave")
    public ResponseEntity<Void> leaveTeam(@PathVariable UUID teamId, @AuthenticationPrincipal UUID userId) {
        teamMemberService.leaveTeam(teamId, userId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
