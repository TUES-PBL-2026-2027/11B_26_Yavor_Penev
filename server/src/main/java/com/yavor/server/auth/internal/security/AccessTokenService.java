package com.yavor.server.auth.internal.security;

import com.yavor.server.auth.api.AccessTokenApi;
import com.yavor.server.auth.api.AccessTokenIdentity;
import com.yavor.server.auth.internal.service.RefreshSessionService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class AccessTokenService implements AccessTokenApi {

    private final JwtUtil jwtUtil;
    private final RefreshSessionService refreshSessionService;

    public AccessTokenService(JwtUtil jwtUtil, RefreshSessionService refreshSessionService) {
        this.jwtUtil = jwtUtil;
        this.refreshSessionService = refreshSessionService;
    }

    @Override
    public Optional<AccessTokenIdentity> authenticate(String accessToken) {
        try {
            Claims claims = jwtUtil.getTokenClaims(accessToken);

            if (claims.getSubject() == null || claims.get("sid", String.class) == null || claims.getExpiration() == null) {
                return Optional.empty();
            }

            UUID userId = UUID.fromString(claims.getSubject());
            UUID sessionId = UUID.fromString(claims.get("sid", String.class));

            return refreshSessionService.getSessionRole(sessionId, userId)
                    .map(role -> new AccessTokenIdentity(userId, sessionId, role.name(), claims.getExpiration().toInstant()));
        } catch (JwtException | IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    @Override
    public boolean isActive(AccessTokenIdentity identity) {
        return identity.expiresAt().isAfter(Instant.now())
                && refreshSessionService.getSessionRole(identity.sessionId(), identity.userId()).isPresent();
    }
}
