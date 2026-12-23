package com.yavor.server.auth.internal.controller;

import com.yavor.server.auth.internal.dto.request.UpdateNotificationPreferencesRequest;
import com.yavor.server.notification.api.NotificationPreferencesApi;
import com.yavor.server.notification.api.NotificationPreferencesView;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/profile/notification-preferences")
public class NotificationPreferencesController {

    private final NotificationPreferencesApi notificationPreferencesApi;

    public NotificationPreferencesController(NotificationPreferencesApi notificationPreferencesApi) {
        this.notificationPreferencesApi = notificationPreferencesApi;
    }

    @GetMapping
    public ResponseEntity<NotificationPreferencesView> getPreferences(@AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK)
                .cacheControl(CacheControl.noStore())
                .body(notificationPreferencesApi.getPreferences(userId));
    }

    @PatchMapping
    public ResponseEntity<NotificationPreferencesView> updatePreferences(
            @AuthenticationPrincipal UUID userId,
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
