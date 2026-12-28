package com.yavor.server.auth.internal.dto.response;

public record CsrfResponse(
        String headerName,
        String token
) {
}
