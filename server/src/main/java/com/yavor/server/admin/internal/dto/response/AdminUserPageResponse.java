package com.yavor.server.admin.internal.dto.response;

import com.yavor.server.auth.api.AdminUserSummary;

import java.util.List;

public record AdminUserPageResponse(
        List<AdminUserSummary> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
