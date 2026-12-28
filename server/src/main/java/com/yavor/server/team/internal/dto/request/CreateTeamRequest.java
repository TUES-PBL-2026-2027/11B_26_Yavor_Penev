package com.yavor.server.team.internal.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTeamRequest(
        @NotBlank
        @Size(max = 100)
        String name,

        String description
) {
}
