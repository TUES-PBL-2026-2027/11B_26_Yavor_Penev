package com.yavor.server.auth.internal.controller;

import com.yavor.server.auth.internal.entity.AuthTokenPurpose;
import com.yavor.server.auth.internal.entity.RefreshSession;
import com.yavor.server.auth.internal.entity.User;
import com.yavor.server.auth.internal.repository.AuthTokenRepository;
import com.yavor.server.auth.internal.repository.RefreshSessionRepository;
import com.yavor.server.auth.internal.repository.UserRepository;
import com.yavor.server.notification.api.NotificationApi;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class AuthSessionTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshSessionRepository refreshSessionRepository;

    @Autowired
    private AuthTokenRepository authTokenRepository;

    @Autowired
    private ObjectMapper objectMapper;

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
    void rotatesRefreshTokenAndRevokesSessionOnLogout() throws Exception {
        registerAndVerify();

        MvcResult loginResult = login("Password123").andExpect(status().isOk()).andReturn();
        Cookie originalCookie = getRefreshCookie(loginResult);
        String originalAccess = getAccessToken(loginResult);
        RefreshSession session = getSession(originalCookie);

        assertThat(loginResult.getResponse().getHeader(HttpHeaders.SET_COOKIE)).contains("HttpOnly", "SameSite=Strict");
        assertThat(originalCookie.getPath()).isEqualTo("/api/v1/auth");
        assertThat(originalCookie.getMaxAge()).isPositive();
        assertThat(loginResult.getResponse().getContentAsString()).doesNotContain(originalCookie.getValue());
        assertThat(session.getTokenHash()).isNotEqualTo(originalCookie.getValue());
        assertAuthenticated(originalAccess);

        MvcResult refreshResult = refresh(originalCookie).andExpect(status().isOk()).andReturn();
        Cookie rotatedCookie = getRefreshCookie(refreshResult);
        String rotatedAccess = getAccessToken(refreshResult);

        assertThat(rotatedCookie.getValue()).isNotEqualTo(originalCookie.getValue());
        assertThat(rotatedAccess).isNotEqualTo(originalAccess);
        assertThat(getSession(rotatedCookie).getId()).isEqualTo(session.getId());
        assertThat(getSession(rotatedCookie).getLastUsedAt()).isNotNull();
        refresh(originalCookie).andExpect(status().isUnauthorized());
        assertAuthenticated(rotatedAccess);

        MvcResult logoutResult = mockMvc.perform(withCsrfToken(post("/api/v1/auth/logout").cookie(rotatedCookie)))
                .andExpect(status().isNoContent()).andReturn();

        assertThat(getRefreshCookie(logoutResult).getMaxAge()).isZero();
        assertThat(getSession(rotatedCookie).getRevokedAt()).isNotNull();
        refresh(rotatedCookie).andExpect(status().isUnauthorized());
        assertUnauthenticated(originalAccess);
        assertUnauthenticated(rotatedAccess);
    }

    @Test
    void requiresCsrfForCookieEndpoints() throws Exception {
        registerAndVerify();

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("Password123")))
                .andExpect(status().isForbidden());

        MvcResult csrfResult = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk()).andReturn();
        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String token = objectMapper.readTree(csrfResult.getResponse().getContentAsString()).get("token").asText();

        assertThat(csrfCookie).isNotNull();

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrfCookie)
                        .header("X-XSRF-TOKEN", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("Password123")))
                .andExpect(status().isOk()).andReturn();
        Cookie refreshCookie = getRefreshCookie(loginResult);

        mockMvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/auth/logout").cookie(refreshCookie))
                .andExpect(status().isForbidden());
    }

    @Test
    void locksAccountAfterRepeatedWrongPasswords() throws Exception {
        registerAndVerify();

        for (int attempt = 1; attempt < 5; attempt++) {
            login("WrongPassword").andExpect(status().isUnauthorized());
            assertThat(getUser().getFailedLoginAttempts()).isEqualTo(attempt);
        }

        login("WrongPassword").andExpect(status().isTooManyRequests());
        User user = getUser();
        assertThat(user.getFailedLoginAttempts()).isEqualTo(5);
        assertThat(user.getLockedUntil()).isAfter(Instant.now());
        login("Password123").andExpect(status().isTooManyRequests());

        user.setLockedUntil(Instant.now().minusSeconds(1));
        userRepository.save(user);

        login("Password123").andExpect(status().isOk());
        assertThat(getUser().getFailedLoginAttempts()).isZero();
        assertThat(getUser().getLockedUntil()).isNull();
    }

    @Test
    void rejectsUnverifiedAndInactiveAccounts() throws Exception {
        register();
        login("Password123").andExpect(status().isForbidden());
        verifyEmail();

        MvcResult loginResult = login("Password123").andExpect(status().isOk()).andReturn();
        User user = getUser();
        user.setActive(false);
        userRepository.save(user);

        login("Password123").andExpect(status().isForbidden());
        refresh(getRefreshCookie(loginResult)).andExpect(status().isUnauthorized());
        assertUnauthenticated(getAccessToken(loginResult));
    }

    @Test
    void rejectsExpiredSessionAndTamperedJwt() throws Exception {
        registerAndVerify();

        MvcResult loginResult = login("Password123").andExpect(status().isOk()).andReturn();
        Cookie cookie = getRefreshCookie(loginResult);
        String accessToken = getAccessToken(loginResult);
        assertUnauthenticated("invalid-token");

        String[] parts = accessToken.split("\\.");
        String invalidSignature = (parts[2].startsWith("A") ? "B" : "A") + parts[2].substring(1);
        assertUnauthenticated(parts[0] + "." + parts[1] + "." + invalidSignature);

        RefreshSession session = getSession(cookie);
        session.setExpiresAt(Instant.now().minusSeconds(1));
        refreshSessionRepository.save(session);

        refresh(cookie).andExpect(status().isUnauthorized());
        assertUnauthenticated(accessToken);
    }

    @Test
    void resetsPasswordAndRevokesAllExistingSessions() throws Exception {
        registerAndVerify();

        MvcResult firstLogin = login("Password123").andExpect(status().isOk()).andReturn();
        MvcResult secondLogin = login("Password123").andExpect(status().isOk()).andReturn();

        forgotPassword().andExpect(status().isNoContent());
        forgotPassword().andExpect(status().isNoContent());

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(notificationApi, times(1)).sendPasswordResetEmail(eq(email), captor.capture(), eq(10L));
        String code = captor.getValue();
        String invalidCode = code.equals("000000") ? "000001" : "000000";

        resetPassword(invalidCode).andExpect(status().isBadRequest());
        assertThat(authTokenRepository.findTopByUserAndPurposeOrderByCreatedAtDesc(getUser(), AuthTokenPurpose.PASSWORD_RESET)
                .orElseThrow().getAttemptCount()).isEqualTo(1);

        resetPassword(code).andExpect(status().isNoContent());

        assertUnauthenticated(getAccessToken(firstLogin));
        assertUnauthenticated(getAccessToken(secondLogin));
        refresh(getRefreshCookie(firstLogin)).andExpect(status().isUnauthorized());
        refresh(getRefreshCookie(secondLogin)).andExpect(status().isUnauthorized());
        login("Password123").andExpect(status().isUnauthorized());
        login("NewPassword123").andExpect(status().isOk());
        resetPassword(code).andExpect(status().isBadRequest());
    }

    private void registerAndVerify() throws Exception {
        register();
        verifyEmail();
    }

    private void register() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstName":"Test","lastName":"User","email":"%s","password":"Password123"}
                                """.formatted(email)))
                .andExpect(status().isCreated());
    }

    private void verifyEmail() throws Exception {
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(notificationApi).sendVerificationEmail(eq(email), captor.capture(), eq(10L));

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","code":"%s"}
                                """.formatted(email, captor.getValue())))
                .andExpect(status().isNoContent());
    }

    private ResultActions login(String password) throws Exception {
        return mockMvc.perform(withCsrfToken(post("/api/v1/auth/login"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody(password)));
    }

    private String loginBody(String password) {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
    }

    private ResultActions refresh(Cookie cookie) throws Exception {
        return mockMvc.perform(withCsrfToken(post("/api/v1/auth/refresh").cookie(cookie)));
    }

    private MockHttpServletRequestBuilder withCsrfToken(MockHttpServletRequestBuilder request) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk()).andReturn();
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        String token = objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();

        assertThat(cookie).isNotNull();
        return request.cookie(cookie).header("X-XSRF-TOKEN", token);
    }

    private ResultActions forgotPassword() throws Exception {
        return mockMvc.perform(post("/api/v1/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s"}
                        """.formatted(email)));
    }

    private ResultActions resetPassword(String code) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/reset-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","code":"%s","newPassword":"NewPassword123","confirmPassword":"NewPassword123"}
                        """.formatted(email, code)));
    }

    private void assertAuthenticated(String accessToken) throws Exception {
        mockMvc.perform(get("/api/v1/auth/register").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isMethodNotAllowed());
    }

    private void assertUnauthenticated(String accessToken) throws Exception {
        mockMvc.perform(get("/api/v1/auth/register").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());
    }

    private User getUser() {
        return userRepository.findByEmail(email).orElseThrow();
    }

    private Cookie getRefreshCookie(MvcResult result) {
        Cookie cookie = result.getResponse().getCookie("refresh_token");
        assertThat(cookie).isNotNull();
        return cookie;
    }

    private String getAccessToken(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accessToken").asText();
    }

    private RefreshSession getSession(Cookie cookie) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(cookie.getValue().getBytes(StandardCharsets.UTF_8));
        return refreshSessionRepository.findByTokenHash(HexFormat.of().formatHex(digest)).orElseThrow();
    }
}
