package com.yavor.server.team.internal.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTeamInvitationRequest(
        @NotBlank
        @Email
        @Size(max = 254)
        String email
) {
}
