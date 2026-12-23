package com.yavor.server.auth.internal.service;

import com.yavor.server.auth.internal.entity.AuthToken;
import com.yavor.server.auth.internal.entity.AuthTokenPurpose;
import com.yavor.server.auth.internal.entity.User;
import com.yavor.server.auth.internal.repository.AuthTokenRepository;
import com.yavor.server.exception.custom.InvalidVerificationCodeException;
import com.yavor.server.exception.custom.VerificationCodeAttemptsExceededException;
import com.yavor.server.exception.custom.VerificationCodeExpiredException;
import com.yavor.server.exception.custom.VerificationResendTooSoonException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Service
public class AuthTokenService {

    private static final int CODE_RANGE = 1_000_000;

    private final AuthTokenRepository authTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();
    private final long expirationMinutes;
    private final long resendCooldownSeconds;
    private final int maxAttempts;

    public AuthTokenService(
            AuthTokenRepository authTokenRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.auth.code-expiration-minutes}") long expirationMinutes,
            @Value("${app.auth.code-resend-cooldown-seconds}") long resendCooldownSeconds,
            @Value("${app.auth.code-max-attempts}") int maxAttempts
    ) {
        this.authTokenRepository = authTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.expirationMinutes = expirationMinutes;
        this.resendCooldownSeconds = resendCooldownSeconds;
        this.maxAttempts = maxAttempts;
    }

    public IssuedCode createCode(User user, AuthTokenPurpose purpose) {
        AuthToken previousToken = authTokenRepository.findTopByUserAndPurposeOrderByCreatedAtDesc(user, purpose)
                .orElse(null);

        return createCode(user, purpose, previousToken, Instant.now());
    }

    public IssuedCode resendCode(User user, AuthTokenPurpose purpose) {
        Instant now = Instant.now();
        AuthToken previousToken = authTokenRepository.findTopByUserAndPurposeOrderByCreatedAtDesc(user, purpose)
                .orElse(null);

        if (previousToken != null) {
            Instant nextAllowedTime = previousToken.getCreatedAt().plusSeconds(resendCooldownSeconds);

            if (nextAllowedTime.isAfter(now)) {
                long remainingSeconds = Duration.between(now, nextAllowedTime).plusMillis(999).toSeconds();
                throw new VerificationResendTooSoonException(
                        "Please wait " + remainingSeconds + " seconds before requesting a new code"
                );
            }
        }

        return createCode(user, purpose, previousToken, now);
    }

    public void verifyCode(User user, AuthTokenPurpose purpose, String rawCode) {
        Instant now = Instant.now();
        AuthToken token = authTokenRepository.findTopByUserAndPurposeOrderByCreatedAtDesc(user, purpose)
                .orElseThrow(() -> new InvalidVerificationCodeException("Invalid verification code"));

        if (token.getConsumedAt() != null) {
            throw new InvalidVerificationCodeException("Invalid verification code");
        }

        if (!token.getExpiresAt().isAfter(now)) {
            throw new VerificationCodeExpiredException("Verification code has expired");
        }

        if (token.getAttemptCount() >= maxAttempts) {
            throw new VerificationCodeAttemptsExceededException("Too many verification attempts. Request a new code.");
        }

        if (!passwordEncoder.matches(rawCode, token.getTokenDigest())) {
            token.setAttemptCount(token.getAttemptCount() + 1);

            if (token.getAttemptCount() >= maxAttempts) {
                throw new VerificationCodeAttemptsExceededException("Too many verification attempts. Request a new code.");
            }

            throw new InvalidVerificationCodeException("Invalid verification code");
        }

        token.setConsumedAt(now);
    }

    private IssuedCode createCode(User user, AuthTokenPurpose purpose, AuthToken previousToken, Instant now) {
        if (previousToken != null && previousToken.getConsumedAt() == null) {
            previousToken.setConsumedAt(now);
        }

        String rawCode = String.format(Locale.ROOT, "%06d", secureRandom.nextInt(CODE_RANGE));

        AuthToken token = new AuthToken();
        token.setUser(user);
        token.setPurpose(purpose);
        token.setTokenDigest(passwordEncoder.encode(rawCode));
        token.setExpiresAt(now.plus(expirationMinutes, ChronoUnit.MINUTES));

        authTokenRepository.save(token);

        return new IssuedCode(rawCode, expirationMinutes);
    }

    record IssuedCode(String code, long expirationMinutes) {}
}
