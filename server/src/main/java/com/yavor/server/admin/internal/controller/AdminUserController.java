package com.yavor.server.admin.internal.controller;

import com.yavor.server.admin.internal.dto.request.AdminUserFilterRequest;
import com.yavor.server.admin.internal.dto.request.AdminUserSortBy;
import com.yavor.server.admin.internal.dto.request.UpdateSystemRoleRequest;
import com.yavor.server.admin.internal.dto.request.UpdateUserActivityRequest;
import com.yavor.server.admin.internal.dto.response.AdminUserPageResponse;
import com.yavor.server.auth.api.AdminUserSummary;
import com.yavor.server.auth.api.AuthAdminApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Tag(name = "Admin")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {

    private final AuthAdminApi authAdminApi;

    public AdminUserController(AuthAdminApi authAdminApi) {
        this.authAdminApi = authAdminApi;
    }

    @Operation(summary = "Searches, filters and lists system users", description = "Required system role: ADMIN.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping
    public ResponseEntity<AdminUserPageResponse> getUsers(@Parameter(hidden = true) @AuthenticationPrincipal UUID administratorId,
                                                         @Valid @ParameterObject @ModelAttribute AdminUserFilterRequest filters) {
        Page<AdminUserSummary> users = authAdminApi.findUsers(administratorId, filters.search(), filters.role(), filters.active(), filters.emailVerified(), pageRequest(filters));
        AdminUserPageResponse response = new AdminUserPageResponse(users.getContent(), users.getNumber(), users.getSize(), users.getTotalElements(), users.getTotalPages());

        return ResponseEntity.status(HttpStatus.OK).cacheControl(CacheControl.noStore()).body(response);
    }

    @Operation(summary = "Returns user account details", description = "Required system role: ADMIN.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping("/{userId}")
    public ResponseEntity<AdminUserSummary> getUser(@Parameter(hidden = true) @AuthenticationPrincipal UUID administratorId, @PathVariable UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).cacheControl(CacheControl.noStore()).body(authAdminApi.getUser(administratorId, userId));
    }

    @Operation(summary = "Changes a user's system role", description = "Required system role: ADMIN. Existing sessions are revoked when the role changes.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PatchMapping("/{userId}/role")
    public ResponseEntity<AdminUserSummary> updateRole(@Parameter(hidden = true) @AuthenticationPrincipal UUID administratorId,
                                                      @PathVariable UUID userId, @Valid @RequestBody UpdateSystemRoleRequest request) {
        return ResponseEntity.status(HttpStatus.OK).cacheControl(CacheControl.noStore()).body(authAdminApi.updateRole(administratorId, userId, request.role()));
    }

    @Operation(summary = "Activates or deactivates a user account", description = "Required system role: ADMIN. Existing sessions are revoked when account activity changes.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PatchMapping("/{userId}/activity")
    public ResponseEntity<AdminUserSummary> updateActivity(@Parameter(hidden = true) @AuthenticationPrincipal UUID administratorId,
                                                          @PathVariable UUID userId, @Valid @RequestBody UpdateUserActivityRequest request) {
        return ResponseEntity.status(HttpStatus.OK).cacheControl(CacheControl.noStore()).body(authAdminApi.updateActivity(administratorId, userId, request.active()));
    }

    private PageRequest pageRequest(AdminUserFilterRequest filters) {
        int page = filters.page() == null ? 0 : filters.page();
        int size = filters.size() == null ? 20 : filters.size();
        AdminUserSortBy sortBy = filters.sortBy() == null ? AdminUserSortBy.CREATED_AT : filters.sortBy();
        Sort.Direction direction = filters.direction() == null ? Sort.Direction.DESC : filters.direction();

        String property = switch (sortBy) {
            case CREATED_AT -> "createdAt";
            case UPDATED_AT -> "updatedAt";
            case EMAIL -> "email";
            case SYSTEM_ROLE -> "systemRole";
        };

        return PageRequest.of(page, size, Sort.by(direction, property).and(Sort.by("id")));
    }
}
