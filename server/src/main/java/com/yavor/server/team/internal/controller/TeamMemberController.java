package com.yavor.server.team.internal.controller;

import com.yavor.server.auth.api.ProfilePicture;
import com.yavor.server.team.internal.dto.request.UpdateMemberRoleRequest;
import com.yavor.server.team.internal.dto.response.TeamMemberResponse;
import com.yavor.server.team.internal.service.TeamMemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@Tag(name = "Team")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/teams/{teamId}")
public class TeamMemberController {

    private final TeamMemberService teamMemberService;

    public TeamMemberController(TeamMemberService teamMemberService) {
        this.teamMemberService = teamMemberService;
    }

    @Operation(summary = "Lists members of the team", description = "Required permission: OWNER, MANAGER, MEMBER.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping("/members")
    public ResponseEntity<List<TeamMemberResponse>> getMembers(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(teamMemberService.getMembers(teamId, userId));
    }

    @Operation(summary = "Returns the profile of a member of the same team", description = "Required permission: OWNER, MANAGER, MEMBER.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping("/members/{targetUserId}/profile")
    public ResponseEntity<TeamMemberResponse> getMemberProfile(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @PathVariable UUID targetUserId) {
        return ResponseEntity.status(HttpStatus.OK)
                .cacheControl(CacheControl.noStore())
                .body(teamMemberService.getMemberProfile(teamId, userId, targetUserId));
    }

    @Operation(summary = "Returns a team member's avatar", description = "Required permission: OWNER, MANAGER, MEMBER.")
    @ApiResponse(responseCode = "200", description = "OK", content = {
            @Content(mediaType = "image/png", schema = @Schema(type = "string", format = "binary")),
            @Content(mediaType = "image/svg+xml", schema = @Schema(type = "string", format = "binary"))
    })
    @GetMapping("/members/{targetUserId}/avatar")
    public ResponseEntity<byte[]> getMemberAvatar(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @PathVariable UUID targetUserId) {
        ProfilePicture picture = teamMemberService.getMemberAvatar(teamId, userId, targetUserId);

        return ResponseEntity.status(HttpStatus.OK)
                .contentType(MediaType.parseMediaType(picture.contentType()))
                .cacheControl(CacheControl.noStore())
                .body(picture.content());
    }

    @Operation(summary = "Promotes or demotes a non-owner team member", description = "Required permission: OWNER.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PatchMapping("/members/{targetUserId}/role")
    public ResponseEntity<TeamMemberResponse> updateMemberRole(
            @PathVariable UUID teamId,
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @PathVariable UUID targetUserId,
            @Valid @RequestBody UpdateMemberRoleRequest request
    ) {
        return ResponseEntity.status(HttpStatus.OK).body(teamMemberService.updateMemberRole(teamId, userId, targetUserId, request));
    }

    @Operation(summary = "Removes a non-owner team member", description = "Required permission: OWNER.")
    @ApiResponse(responseCode = "204", description = "No Content", content = @Content)
    @DeleteMapping("/members/{targetUserId}")
    public ResponseEntity<Void> removeMember(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @PathVariable UUID targetUserId) {
        teamMemberService.removeMember(teamId, userId, targetUserId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @Operation(summary = "Leaves a team as a non-owner member", description = "Required permission: MANAGER, MEMBER.")
    @ApiResponse(responseCode = "204", description = "No Content", content = @Content)
    @PostMapping("/leave")
    public ResponseEntity<Void> leaveTeam(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        teamMemberService.leaveTeam(teamId, userId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
