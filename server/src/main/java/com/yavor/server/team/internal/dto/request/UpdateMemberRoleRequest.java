package com.yavor.server.team.internal.dto.request;

import com.yavor.server.team.api.TeamRole;
import jakarta.validation.constraints.NotNull;

public record UpdateMemberRoleRequest(
        @NotNull
        TeamRole role
) {
}
