package com.yavor.server.notification.internal.controller;

import com.yavor.server.auth.internal.dto.request.LoginRequest;
import com.yavor.server.auth.internal.dto.request.RegisterRequest;
import com.yavor.server.auth.internal.dto.request.VerifyEmailRequest;
import com.yavor.server.auth.internal.repository.UserRepository;
import com.yavor.server.auth.internal.service.AuthService;
import com.yavor.server.notification.api.NotificationApi;
import com.yavor.server.notification.api.NotificationPreferencesApi;
import com.yavor.server.notification.api.NotificationPreferencesView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class NotificationPreferencesControllerTests {

    private static final String PREFERENCES_URL = "/api/v1/profile/notification-preferences";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private NotificationPreferencesApi notificationPreferencesApi;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private NotificationApi notificationApi;

    private MockMvc mockMvc;
    private final List<UUID> createdUsers = new ArrayList<>();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @AfterEach
    void cleanUp() {
        createdUsers.forEach(userRepository::deleteById);
    }

    @Test
    void initializesPreferencesForNewUserAndUpdatesThemIndependently() throws Exception {
        TestUser user = createUser();
        Integer rows = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM notification_preferences WHERE user_id = ?",
                Integer.class,
                user.id()
        );

        assertThat(rows).isEqualTo(1);
        getPreferences(user).andExpect(status().isOk())
                .andExpect(jsonPath("$.taskAssignmentEnabled").value(true))
                .andExpect(jsonPath("$.deadlineReminderEnabled").value(true));

        updatePreferences(user, """
                {"taskAssignmentEnabled":false}
                """).andExpect(status().isOk())
                .andExpect(jsonPath("$.taskAssignmentEnabled").value(false))
                .andExpect(jsonPath("$.deadlineReminderEnabled").value(true));

        assertThat(notificationPreferencesApi.getPreferences(user.id()))
                .isEqualTo(new NotificationPreferencesView(false, true));

        notificationPreferencesApi.initializePreferences(user.id());
        assertThat(notificationPreferencesApi.getPreferences(user.id()))
                .isEqualTo(new NotificationPreferencesView(false, true));

        updatePreferences(user, """
                {"deadlineReminderEnabled":false}
                """).andExpect(status().isOk());
        assertThat(notificationPreferencesApi.getPreferences(user.id()))
                .isEqualTo(new NotificationPreferencesView(false, false));

        updatePreferences(user, """
                {"taskAssignmentEnabled":true}
                """).andExpect(status().isOk());
        getPreferences(user).andExpect(status().isOk())
                .andExpect(jsonPath("$.taskAssignmentEnabled").value(true))
                .andExpect(jsonPath("$.deadlineReminderEnabled").value(false));
    }

    @Test
    void changesOnlyCurrentUsersPreferences() throws Exception {
        TestUser firstUser = createUser();
        TestUser secondUser = createUser();

        updatePreferences(firstUser, """
                {"taskAssignmentEnabled":false,"deadlineReminderEnabled":false}
                """).andExpect(status().isOk());

        assertThat(notificationPreferencesApi.getPreferences(firstUser.id()))
                .isEqualTo(new NotificationPreferencesView(false, false));
        assertThat(notificationPreferencesApi.getPreferences(secondUser.id()))
                .isEqualTo(new NotificationPreferencesView(true, true));
    }

    @Test
    void requiresAuthenticationAndAtLeastOnePreferenceField() throws Exception {
        mockMvc.perform(get(PREFERENCES_URL)).andExpect(status().isUnauthorized());
        mockMvc.perform(patch(PREFERENCES_URL).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"taskAssignmentEnabled":false,"deadlineReminderEnabled":false}
                                """))
                .andExpect(status().isUnauthorized());

        TestUser user = createUser();
        mockMvc.perform(patch(PREFERENCES_URL).header(HttpHeaders.AUTHORIZATION, bearer(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        assertThat(notificationPreferencesApi.getPreferences(user.id()))
                .isEqualTo(new NotificationPreferencesView(true, true));
    }

    private TestUser createUser() {
        String email = "preferences-test-" + UUID.randomUUID() + "@example.com";
        String password = "Password123";
        authService.registerUser(new RegisterRequest("Test", "User", email, password));

        UUID userId = userRepository.findByEmail(email).orElseThrow().getId();
        createdUsers.add(userId);

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(notificationApi).sendVerificationEmail(eq(email), captor.capture(), eq(10L));
        authService.verifyEmail(new VerifyEmailRequest(email, captor.getValue()));

        String token = authService.loginUser(new LoginRequest(email, password)).response().accessToken();
        return new TestUser(userId, token);
    }

    private ResultActions getPreferences(TestUser user) throws Exception {
        return mockMvc.perform(get(PREFERENCES_URL).header(HttpHeaders.AUTHORIZATION, bearer(user)));
    }

    private ResultActions updatePreferences(TestUser user, String body) throws Exception {
        return mockMvc.perform(patch(PREFERENCES_URL).header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String bearer(TestUser user) {
        return "Bearer " + user.accessToken();
    }

    private record TestUser(UUID id, String accessToken) {}
}
