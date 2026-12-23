package com.yavor.server.auth.internal.service;

import com.yavor.server.auth.internal.dto.response.AuthResponse;
import com.yavor.server.auth.internal.entity.RefreshSession;
import com.yavor.server.auth.internal.entity.SystemRole;
import com.yavor.server.auth.internal.entity.User;
import com.yavor.server.auth.internal.repository.RefreshSessionRepository;
import com.yavor.server.auth.internal.repository.UserRepository;
import com.yavor.server.auth.internal.security.JwtUtil;
import com.yavor.server.exception.custom.InvalidSessionException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
public class RefreshSessionService {

    private final RefreshSessionRepository refreshSessionRepository;
    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;
    private final long sessionDays;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshSessionService(
            RefreshSessionRepository refreshSessionRepository,
            UserRepository userRepository,
            JwtUtil jwtUtil,
            @Value("${app.auth.refresh-session-days}") long sessionDays
    ) {
        this.refreshSessionRepository = refreshSessionRepository;
        this.userRepository = userRepository;
        this.jwtUtil = jwtUtil;
        this.sessionDays = sessionDays;
    }

    public SessionTokens createSession(User user) {
        Instant now = Instant.now();
        String rawToken = generateRefreshToken();

        RefreshSession session = new RefreshSession();
        session.setUser(user);
        session.setTokenHash(hashToken(rawToken));
        session.setExpiresAt(now.plus(sessionDays, ChronoUnit.DAYS));

        RefreshSession savedSession = refreshSessionRepository.save(session);

        return createSessionTokens(savedSession, user, rawToken, now);
    }

    @Transactional
    public SessionTokens refresh(String rawToken) {
        User user = findUserForUpdate(rawToken)
                .orElseThrow(() -> new InvalidSessionException("Invalid or expired session"));

        RefreshSession session = refreshSessionRepository.findByTokenHash(hashToken(rawToken))
                .orElseThrow(() -> new InvalidSessionException("Invalid or expired session"));
        Instant now = Instant.now();

        if (session.getRevokedAt() != null || !session.getExpiresAt().isAfter(now)
                || !user.isActive() || user.getEmailVerifiedAt() == null) {
            throw new InvalidSessionException("Invalid or expired session");
        }

        String newToken = generateRefreshToken();
        session.setTokenHash(hashToken(newToken));
        session.setLastUsedAt(now);

        return createSessionTokens(session, user, newToken, now);
    }

    @Transactional
    public void logout(String rawToken) {
        if (findUserForUpdate(rawToken).isEmpty()) {
            return;
        }

        refreshSessionRepository.findByTokenHash(hashToken(rawToken)).ifPresent(session -> {
            if (session.getRevokedAt() == null) {
                session.setRevokedAt(Instant.now());
            }
        });
    }

    public void revokeAllSessions(UUID userId) {
        refreshSessionRepository.revokeAllByUserId(userId, Instant.now());
    }

    @Transactional(readOnly = true)
    public Optional<SystemRole> getSessionRole(UUID sessionId, UUID userId) {
        return refreshSessionRepository.findActiveSession(sessionId, userId, Instant.now())
                .map(session -> session.getUser().getSystemRole());
    }

    private Optional<User> findUserForUpdate(String rawToken) {
        if (rawToken == null || !rawToken.matches("[A-Za-z0-9_-]{43}")) {
            return Optional.empty();
        }

        // Lock the user before changing a session, including during password resets.
        return refreshSessionRepository.findUserIdByTokenHash(hashToken(rawToken))
                .flatMap(userRepository::findByIdForUpdate);
    }

    private SessionTokens createSessionTokens(RefreshSession session, User user, String rawToken, Instant now) {
        long refreshExpiresIn = Math.max(0, Duration.between(now, session.getExpiresAt()).toSeconds());
        long accessExpiresIn = Math.min(jwtUtil.getExpirationSeconds(), refreshExpiresIn);
        String accessToken = jwtUtil.generateToken(user.getId(), session.getId(), user.getSystemRole().name(), session.getExpiresAt());

        return new SessionTokens(new AuthResponse(accessToken, accessExpiresIn), rawToken, refreshExpiresIn);
    }

    private String generateRefreshToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record SessionTokens(AuthResponse response, String refreshToken, long refreshExpiresIn) {}
}
