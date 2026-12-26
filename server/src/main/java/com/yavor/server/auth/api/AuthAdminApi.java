package com.yavor.server.auth.api;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.UUID;

public interface AuthAdminApi {

    Page<AdminUserSummary> findUsers(UUID administratorId, String search, SystemRole role, Boolean active, Boolean emailVerified, Pageable pageable);
    AdminUserSummary getUser(UUID administratorId, UUID targetUserId);
    AdminUserSummary updateRole(UUID administratorId, UUID targetUserId, SystemRole role);
    AdminUserSummary updateActivity(UUID administratorId, UUID targetUserId, boolean active);
    AuthMetrics getMetrics(UUID administratorId, Instant now);
}
