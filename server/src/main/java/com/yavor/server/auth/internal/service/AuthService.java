package com.yavor.server.auth.internal.service;

import com.yavor.server.auth.event.PasswordResetEmailRequestedEvent;
import com.yavor.server.auth.event.UserRegisteredEvent;
import com.yavor.server.auth.event.VerificationEmailRequestedEvent;
import com.yavor.server.auth.internal.dto.request.*;
import com.yavor.server.auth.internal.entity.AuthTokenPurpose;
import com.yavor.server.auth.internal.entity.User;
import com.yavor.server.auth.internal.entity.UserProfile;
import com.yavor.server.auth.internal.repository.UserProfileRepository;
import com.yavor.server.auth.internal.repository.UserRepository;
import com.yavor.server.exception.custom.*;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Service
public class AuthService {

    private static final Logger logger = LoggerFactory.getLogger(AuthService.class);
    private static final int MAX_PASSWORD_BYTES = 72;

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthTokenService authTokenService;
    private final ApplicationEventPublisher eventPublisher;
    private final RefreshSessionService refreshSessionService;
    private final int loginMaxAttempts;
    private final long loginLockMinutes;
    private final String dummyPasswordHash;

    public AuthService(
            UserRepository userRepository,
            UserProfileRepository userProfileRepository,
            PasswordEncoder passwordEncoder,
            AuthTokenService authTokenService,
            ApplicationEventPublisher eventPublisher,
            RefreshSessionService refreshSessionService,
            @Value("${app.auth.login-max-attempts}") int loginMaxAttempts,
            @Value("${app.auth.login-lock-minutes}") long loginLockMinutes
    ) {
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.authTokenService = authTokenService;
        this.eventPublisher = eventPublisher;
        this.refreshSessionService = refreshSessionService;
        this.loginMaxAttempts = loginMaxAttempts;
        this.loginLockMinutes = loginLockMinutes;
        this.dummyPasswordHash = passwordEncoder.encode("invalid-account-password");
    }

    @Transactional
    public void registerUser(RegisterRequest request) {
        String email = normalizeEmail(request.email());

        validatePasswordLength(request.password());

        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email already exists");
        }

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));

        User savedUser = saveUser(user);

        UserProfile profile = new UserProfile();
        profile.setUser(savedUser);
        profile.setFirstName(request.firstName().trim());
        profile.setLastName(request.lastName().trim());

        userProfileRepository.save(profile);
        eventPublisher.publishEvent(new UserRegisteredEvent(savedUser.getId()));

        AuthTokenService.IssuedCode code = authTokenService.createCode(savedUser, AuthTokenPurpose.EMAIL_VERIFICATION);
        sendVerificationEmailAfterCommit(savedUser, code);
    }

    @Transactional(noRollbackFor = {InvalidVerificationCodeException.class,VerificationCodeAttemptsExceededException.class})
    public void verifyEmail(VerifyEmailRequest request) {
        User user = userRepository.findByEmailForUpdate(normalizeEmail(request.email()))
                .orElseThrow(() -> new InvalidVerificationCodeException("Invalid verification code"));

        if (!user.isActive() || user.getEmailVerifiedAt() != null) {
            throw new InvalidVerificationCodeException("Invalid verification code");
        }

        authTokenService.verifyCode(user, AuthTokenPurpose.EMAIL_VERIFICATION, request.code());
        user.setEmailVerifiedAt(Instant.now());
    }

    @Transactional
    public void resendVerificationCode(ResendVerificationCodeRequest request) {
        User user = userRepository.findByEmailForUpdate(normalizeEmail(request.email()))
                .orElse(null);

        if (user == null || !user.isActive() || user.getEmailVerifiedAt() != null) {
            return;
        }

        AuthTokenService.IssuedCode code = authTokenService.resendCode(user, AuthTokenPurpose.EMAIL_VERIFICATION);
        sendVerificationEmailAfterCommit(user, code);
    }

    @Transactional(noRollbackFor = {InvalidCredentialsException.class, AccountLockedException.class})
    public RefreshSessionService.SessionTokens loginUser(LoginRequest request) {
        validatePasswordLength(request.password());

        User user = userRepository.findByEmailForUpdate(normalizeEmail(request.email())).orElse(null);
        Instant now = Instant.now();

        if (user == null) {
            passwordEncoder.matches(request.password(), dummyPasswordHash);
            throw new InvalidCredentialsException("Invalid email or password");
        }

        if (user.getLockedUntil() != null) {
            if (user.getLockedUntil().isAfter(now)) {
                throw new AccountLockedException("Too many login attempts. Try again later.");
            }

            user.setLockedUntil(null);
            user.setFailedLoginAttempts(0);
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            user.setFailedLoginAttempts(user.getFailedLoginAttempts() + 1);

            if (user.getFailedLoginAttempts() >= loginMaxAttempts) {
                user.setLockedUntil(now.plus(loginLockMinutes, ChronoUnit.MINUTES));
                throw new AccountLockedException("Too many login attempts. Try again later.");
            }

            throw new InvalidCredentialsException("Invalid email or password");
        }

        if (!user.isActive()) {
            throw new AccessDeniedException("User account is inactive");
        }

        if (user.getEmailVerifiedAt() == null) {
            throw new EmailNotVerifiedException("Email is not verified");
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);

        return refreshSessionService.createSession(user);
    }

    @Transactional
    public void requestPasswordReset(ForgotPasswordRequest request) {
        User user = userRepository.findByEmailForUpdate(normalizeEmail(request.email())).orElse(null);

        if (user == null || !user.isActive() || user.getEmailVerifiedAt() == null) {
            return;
        }

        AuthTokenService.IssuedCode code;

        try {
            code = authTokenService.resendCode(user, AuthTokenPurpose.PASSWORD_RESET);
        } catch (VerificationResendTooSoonException exception) {
            return;
        }

        sendEmailAfterCommit(() -> {
            try {
                eventPublisher.publishEvent(new PasswordResetEmailRequestedEvent(user.getId(), user.getEmail(), code.code(), code.expirationMinutes()));
            } catch (EmailDeliveryException exception) {
                logger.warn("Password reset email delivery failed", exception);
            }
        });
    }

    @Transactional(noRollbackFor = {
            InvalidVerificationCodeException.class,
            VerificationCodeAttemptsExceededException.class
    })
    public void resetPassword(ResetPasswordRequest request) {
        validatePasswordLength(request.newPassword());

        if (!request.newPassword().equals(request.confirmPassword())) {
            throw new InvalidRequestException("Passwords do not match");
        }

        User user = userRepository.findByEmailForUpdate(normalizeEmail(request.email()))
                .orElseThrow(() -> new InvalidVerificationCodeException("Invalid verification code"));

        if (!user.isActive() || user.getEmailVerifiedAt() == null) {
            throw new InvalidVerificationCodeException("Invalid verification code");
        }

        authTokenService.verifyCode(user, AuthTokenPurpose.PASSWORD_RESET, request.code());
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        refreshSessionService.revokeAllSessions(user.getId());
    }

    private User saveUser(User user) {
        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation
                    && "uq_users_email".equalsIgnoreCase(violation.getConstraintName())) {
                throw new DuplicateResourceException("Email already exists");
            }

            throw exception;
        }
    }

    private void sendVerificationEmailAfterCommit(User user, AuthTokenService.IssuedCode code) {
        sendEmailAfterCommit(() -> eventPublisher.publishEvent(new VerificationEmailRequestedEvent(user.getId(), user.getEmail(), code.code(), code.expirationMinutes())));
    }

    private void sendEmailAfterCommit(Runnable sendEmail) {
        // Send the code only after the account and token changes are committed.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                sendEmail.run();
            }
        });
    }

    private void validatePasswordLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new InvalidRequestException("Password exceeds the maximum supported length");
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
