package com.yavor.server.auth.internal.controller;

import com.yavor.server.auth.api.ProfilePicture;
import com.yavor.server.auth.internal.dto.request.UpdateProfileRequest;
import com.yavor.server.auth.internal.dto.response.ProfileResponse;
import com.yavor.server.auth.internal.service.AvatarService;
import com.yavor.server.auth.internal.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/profile")
public class ProfileController {

    private final ProfileService profileService;
    private final AvatarService avatarService;

    public ProfileController(ProfileService profileService, AvatarService avatarService) {
        this.profileService = profileService;
        this.avatarService = avatarService;
    }

    @GetMapping
    public ResponseEntity<ProfileResponse> getProfile(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK)
                .cacheControl(CacheControl.noStore())
                .body(profileService.getProfile(userId));
    }

    @PatchMapping
    public ResponseEntity<ProfileResponse> updateProfile(
            @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        return ResponseEntity.status(HttpStatus.OK)
                .cacheControl(CacheControl.noStore())
                .body(profileService.updateProfile(userId, request));
    }

    @GetMapping("/avatar")
    public ResponseEntity<byte[]> getAvatar(@AuthenticationPrincipal UUID userId) {
        ProfilePicture picture = avatarService.getAvatar(userId);

        return ResponseEntity.status(HttpStatus.OK)
                .contentType(MediaType.parseMediaType(picture.contentType()))
                .cacheControl(CacheControl.noStore())
                .body(picture.content());
    }

    @PutMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> uploadAvatar(@AuthenticationPrincipal UUID userId, @RequestParam("file") MultipartFile file) {
        avatarService.uploadAvatar(userId, file);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @DeleteMapping("/avatar")
    public ResponseEntity<Void> removeAvatar(@AuthenticationPrincipal UUID userId) {
        avatarService.removeAvatar(userId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
