package com.yavor.server.auth.internal.controller;

import com.yavor.server.auth.api.ProfilePicture;
import com.yavor.server.auth.internal.dto.request.UpdateProfileRequest;
import com.yavor.server.auth.internal.dto.response.ProfileResponse;
import com.yavor.server.auth.internal.service.AvatarService;
import com.yavor.server.auth.internal.service.ProfileService;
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
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Tag(name = "Auth & Profile")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/profile")
public class ProfileController {

    private final ProfileService profileService;
    private final AvatarService avatarService;

    public ProfileController(ProfileService profileService, AvatarService avatarService) {
        this.profileService = profileService;
        this.avatarService = avatarService;
    }

    @Operation(summary = "Returns the current user's profile")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping
    public ResponseEntity<ProfileResponse> getProfile(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK)
                .cacheControl(CacheControl.noStore())
                .body(profileService.getProfile(userId));
    }

    @Operation(summary = "Updates the current user's name fields", description = "At least one name field is required.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PatchMapping
    public ResponseEntity<ProfileResponse> updateProfile(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        return ResponseEntity.status(HttpStatus.OK)
                .cacheControl(CacheControl.noStore())
                .body(profileService.updateProfile(userId, request));
    }

    @Operation(summary = "Returns the current user's custom or default avatar")
    @ApiResponse(responseCode = "200", description = "OK", content = {
            @Content(mediaType = "image/png", schema = @Schema(type = "string", format = "binary")),
            @Content(mediaType = "image/svg+xml", schema = @Schema(type = "string", format = "binary"))
    })
    @GetMapping("/avatar")
    public ResponseEntity<byte[]> getAvatar(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        ProfilePicture picture = avatarService.getAvatar(userId);

        return ResponseEntity.status(HttpStatus.OK)
                .contentType(MediaType.parseMediaType(picture.contentType()))
                .cacheControl(CacheControl.noStore())
                .body(picture.content());
    }

    @Operation(summary = "Uploads or replaces the current user's avatar")
    @ApiResponse(responseCode = "204", description = "No Content", content = @Content)
    @PutMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> uploadAvatar(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @RequestParam("file") MultipartFile file) {
        avatarService.uploadAvatar(userId, file);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @Operation(summary = "Removes the custom avatar")
    @ApiResponse(responseCode = "204", description = "No Content", content = @Content)
    @DeleteMapping("/avatar")
    public ResponseEntity<Void> removeAvatar(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        avatarService.removeAvatar(userId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
