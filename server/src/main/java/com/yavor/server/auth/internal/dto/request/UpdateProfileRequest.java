package com.yavor.server.auth.internal.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Pattern(regexp = "(?sU).*\\S.*", message = "must not be blank")
        @Size(max = 100)
        String firstName,

        @Pattern(regexp = "(?sU).*\\S.*", message = "must not be blank")
        @Size(max = 100)
        String lastName
) {
}
