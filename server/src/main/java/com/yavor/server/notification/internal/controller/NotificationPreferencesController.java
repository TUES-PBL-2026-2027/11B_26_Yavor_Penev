package com.yavor.server.notification.internal.controller;

import com.yavor.server.notification.internal.dto.request.UpdateNotificationPreferencesRequest;
import com.yavor.server.notification.api.NotificationPreferencesApi;
import com.yavor.server.notification.api.NotificationPreferencesView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Tag(name = "Auth & Profile")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/profile/notification-preferences")
public class NotificationPreferencesController {

    private final NotificationPreferencesApi notificationPreferencesApi;

    public NotificationPreferencesController(NotificationPreferencesApi notificationPreferencesApi) {
        this.notificationPreferencesApi = notificationPreferencesApi;
    }

    @Operation(summary = "Returns the current user's email notification preferences")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping
    public ResponseEntity<NotificationPreferencesView> getPreferences(@Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK)
                .cacheControl(CacheControl.noStore())
                .body(notificationPreferencesApi.getPreferences(userId));
    }

    @Operation(summary = "Updates one or both email notification preferences", description = "At least one preference is required.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PatchMapping
    public ResponseEntity<NotificationPreferencesView> updatePreferences(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @Valid @RequestBody UpdateNotificationPreferencesRequest request
    ) {
        NotificationPreferencesView preferences = notificationPreferencesApi.updatePreferences(
                userId,
                request.taskAssignmentEnabled(),
                request.deadlineReminderEnabled()
        );

        return ResponseEntity.status(HttpStatus.OK)
                .cacheControl(CacheControl.noStore())
                .body(preferences);
    }
}
