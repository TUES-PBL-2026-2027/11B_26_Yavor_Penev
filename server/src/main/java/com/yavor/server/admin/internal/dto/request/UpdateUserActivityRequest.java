package com.yavor.server.admin.internal.dto.request;

import jakarta.validation.constraints.NotNull;

public record UpdateUserActivityRequest(@NotNull Boolean active) {
}
