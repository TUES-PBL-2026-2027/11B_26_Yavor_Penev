package com.yavor.server.admin.internal.dto.request;

import com.yavor.server.auth.api.SystemRole;
import jakarta.validation.constraints.NotNull;

public record UpdateSystemRoleRequest(@NotNull SystemRole role) {
}
