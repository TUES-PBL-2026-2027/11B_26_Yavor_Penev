package com.yavor.server.auth.internal.service;

import com.yavor.server.auth.internal.entity.AuthToken;
import com.yavor.server.auth.internal.entity.AuthTokenPurpose;
import com.yavor.server.auth.internal.entity.User;
import com.yavor.server.auth.internal.repository.AuthTokenRepository;
import com.yavor.server.exception.custom.VerificationCodeExpiredException;
import com.yavor.server.exception.custom.VerificationResendTooSoonException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class AuthTokenServiceTests {

    private AuthTokenRepository authTokenRepository;
    private PasswordEncoder passwordEncoder;
    private AuthTokenService authTokenService;
    private User user;

    @BeforeEach
    void setUp() {
        authTokenRepository = mock(AuthTokenRepository.class);
        passwordEncoder = new BCryptPasswordEncoder(4);
        authTokenService = new AuthTokenService(authTokenRepository, passwordEncoder, 10, 60, 5);
        user = new User();
    }

    @Test
    void rejectsExpiredCode() {
        AuthToken token = createPreviousToken(Instant.now().minusSeconds(1), Instant.now().minusSeconds(601));

        assertThrows(VerificationCodeExpiredException.class, () ->
                authTokenService.verifyCode(user, AuthTokenPurpose.EMAIL_VERIFICATION, "123456"));

        assertThat(token.getConsumedAt()).isNull();
        assertThat(token.getAttemptCount()).isZero();
    }

    @Test
    void rejectsResendDuringCooldown() {
        AuthToken token = createPreviousToken(Instant.now().plusSeconds(600), Instant.now());

        assertThrows(VerificationResendTooSoonException.class, () ->
                authTokenService.resendCode(user, AuthTokenPurpose.EMAIL_VERIFICATION));

        assertThat(token.getConsumedAt()).isNull();
        verify(authTokenRepository, never()).save(any(AuthToken.class));
    }

    @Test
    void replacesPreviousCodeAfterCooldown() {
        AuthToken previousToken = createPreviousToken(Instant.now().plusSeconds(500), Instant.now().minusSeconds(61));

        AuthTokenService.IssuedCode code = authTokenService.resendCode(user, AuthTokenPurpose.EMAIL_VERIFICATION);

        ArgumentCaptor<AuthToken> captor = ArgumentCaptor.forClass(AuthToken.class);
        verify(authTokenRepository).save(captor.capture());

        AuthToken newToken = captor.getValue();
        assertThat(previousToken.getConsumedAt()).isNotNull();
        assertThat(code.code()).matches("[0-9]{6}");
        assertThat(code.expirationMinutes()).isEqualTo(10);
        assertThat(passwordEncoder.matches(code.code(), newToken.getTokenDigest())).isTrue();
        assertThat(newToken.getAttemptCount()).isZero();
        assertThat(newToken.getConsumedAt()).isNull();
        assertThat(newToken.getExpiresAt()).isAfter(Instant.now());
    }

    private AuthToken createPreviousToken(Instant expiresAt, Instant createdAt) {
        AuthToken token = new AuthToken();
        token.setUser(user);
        token.setPurpose(AuthTokenPurpose.EMAIL_VERIFICATION);
        token.setTokenDigest(passwordEncoder.encode("123456"));
        token.setExpiresAt(expiresAt);
        token.setCreatedAt(createdAt);

        when(authTokenRepository.findTopByUserAndPurposeOrderByCreatedAtDesc(user, AuthTokenPurpose.EMAIL_VERIFICATION))
                .thenReturn(Optional.of(token));

        return token;
    }
}
