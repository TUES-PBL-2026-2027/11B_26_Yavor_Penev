package com.yavor.server.admin.internal.dto.request;

import com.yavor.server.auth.api.SystemRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Sort;

public record AdminUserFilterRequest(
        @Size(max = 200)
        String search,
        SystemRole role,
        Boolean active,
        Boolean emailVerified,
        @Schema(defaultValue = "CREATED_AT")
        AdminUserSortBy sortBy,
        @Schema(defaultValue = "DESC")
        Sort.Direction direction,
        @Min(0)
        @Schema(defaultValue = "0")
        Integer page,
        @Min(1)
        @Max(100)
        @Schema(defaultValue = "20")
        Integer size
) {
}
