package com.yavor.server.auth.internal.controller;

import com.yavor.server.auth.internal.entity.AuthToken;
import com.yavor.server.auth.internal.entity.AuthTokenPurpose;
import com.yavor.server.auth.internal.entity.SystemRole;
import com.yavor.server.auth.internal.entity.User;
import com.yavor.server.auth.internal.entity.UserProfile;
import com.yavor.server.auth.internal.repository.AuthTokenRepository;
import com.yavor.server.auth.internal.repository.UserProfileRepository;
import com.yavor.server.auth.internal.repository.UserRepository;
import com.yavor.server.notification.api.NotificationApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class AuthRegistrationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserProfileRepository userProfileRepository;

    @Autowired
    private AuthTokenRepository authTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private NotificationApi notificationApi;

    private MockMvc mockMvc;
    private String email;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        email = "auth-test-" + UUID.randomUUID() + "@example.com";
    }

    @AfterEach
    void cleanUp() {
        userRepository.findByEmail(email).ifPresent(user -> userRepository.deleteById(user.getId()));
    }

    @Test
    void registersAndVerifiesEmail() throws Exception {
        register().andExpect(status().isCreated());

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(notificationApi).sendVerificationEmail(eq(email), captor.capture(), eq(10L));
        String code = captor.getValue();

        User user = userRepository.findByEmail(email).orElseThrow();
        UserProfile profile = userProfileRepository.findById(user.getId()).orElseThrow();
        AuthToken token = getToken(user);

        assertThat(user.getSystemRole()).isEqualTo(SystemRole.USER);
        assertThat(user.isActive()).isTrue();
        assertThat(user.getEmailVerifiedAt()).isNull();
        assertThat(passwordEncoder.matches("Password123", user.getPasswordHash())).isTrue();
        assertThat(profile.getFirstName()).isEqualTo("Test");
        assertThat(profile.getLastName()).isEqualTo("User");
        assertThat(code).matches("[0-9]{6}");
        assertThat(passwordEncoder.matches(code, token.getTokenDigest())).isTrue();

        verifyEmail(code).andExpect(status().isNoContent());

        assertThat(userRepository.findByEmail(email).orElseThrow().getEmailVerifiedAt()).isNotNull();
        assertThat(getToken(user).getConsumedAt()).isNotNull();
        verifyEmail(code).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsDuplicateRegistration() throws Exception {
        register().andExpect(status().isCreated());
        register().andExpect(status().isConflict());

        verify(notificationApi, times(1)).sendVerificationEmail(eq(email), anyString(), eq(10L));
    }

    @Test
    void persistsInvalidAttemptsAndRejectsCodeAfterLimit() throws Exception {
        register().andExpect(status().isCreated());

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(notificationApi).sendVerificationEmail(eq(email), captor.capture(), eq(10L));
        String code = captor.getValue();
        String invalidCode = code.equals("000000") ? "000001" : "000000";
        User user = userRepository.findByEmail(email).orElseThrow();

        for (int attempt = 1; attempt < 5; attempt++) {
            verifyEmail(invalidCode).andExpect(status().isBadRequest());
            assertThat(getToken(user).getAttemptCount()).isEqualTo(attempt);
        }

        verifyEmail(invalidCode).andExpect(status().isTooManyRequests());
        assertThat(getToken(user).getAttemptCount()).isEqualTo(5);
        verifyEmail(code).andExpect(status().isTooManyRequests());
        assertThat(userRepository.findByEmail(email).orElseThrow().getEmailVerifiedAt()).isNull();
    }

    @Test
    void rejectsImmediateResend() throws Exception {
        register().andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/resend-code")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s"}
                                """.formatted(email)))
                .andExpect(status().isTooManyRequests());

        verify(notificationApi, times(1)).sendVerificationEmail(eq(email), anyString(), eq(10L));
    }

    private ResultActions register() throws Exception {
        return mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                            "firstName": "Test",
                            "lastName": "User",
                            "email": "%s",
                            "password": "Password123"
                        }
                        """.formatted(email.toUpperCase(Locale.ROOT))));
    }

    private ResultActions verifyEmail(String code) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/verify-email")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "code": "%s"}
                        """.formatted(email, code)));
    }

    private AuthToken getToken(User user) {
        return authTokenRepository.findTopByUserAndPurposeOrderByCreatedAtDesc(user, AuthTokenPurpose.EMAIL_VERIFICATION)
                .orElseThrow();
    }
}
