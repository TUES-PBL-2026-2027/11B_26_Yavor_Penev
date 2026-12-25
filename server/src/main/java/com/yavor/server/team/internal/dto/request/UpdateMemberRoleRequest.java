package com.yavor.server.team.internal.dto.request;

import com.yavor.server.team.api.TeamRole;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record UpdateMemberRoleRequest(
        @NotNull
        @Schema(implementation = String.class, allowableValues = {"MANAGER", "MEMBER"})
        TeamRole role
) {
}
