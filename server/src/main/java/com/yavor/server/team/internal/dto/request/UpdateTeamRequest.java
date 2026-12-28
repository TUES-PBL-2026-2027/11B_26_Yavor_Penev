package com.yavor.server.team.internal.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateTeamRequest(
        @Pattern(regexp = "(?sU).*\\S.*", message = "must not be blank")
        @Size(max = 100)
        String name,

        String description
) {
}
