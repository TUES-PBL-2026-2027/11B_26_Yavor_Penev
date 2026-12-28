package com.yavor.server.admin.internal.controller;

import com.yavor.server.admin.internal.dto.response.AdminMetricsResponse;
import com.yavor.server.auth.api.AuthAdminApi;
import com.yavor.server.auth.api.SystemRole;
import com.yavor.server.auth.internal.dto.request.LoginRequest;
import com.yavor.server.auth.internal.dto.request.RegisterRequest;
import com.yavor.server.auth.internal.dto.request.VerifyEmailRequest;
import com.yavor.server.auth.internal.entity.User;
import com.yavor.server.auth.internal.repository.UserRepository;
import com.yavor.server.auth.internal.service.AuthService;
import com.yavor.server.auth.internal.service.RefreshSessionService;
import com.yavor.server.chat.internal.dto.request.ChatMessageRequest;
import com.yavor.server.chat.internal.service.ChatMessageService;
import com.yavor.server.exception.custom.AccessDeniedException;
import com.yavor.server.exception.custom.InvalidSessionException;
import com.yavor.server.notification.api.NotificationApi;
import com.yavor.server.task.api.TaskStatus;
import com.yavor.server.task.internal.dto.request.CreateTaskRequest;
import com.yavor.server.task.internal.dto.request.UpdateTaskStatusRequest;
import com.yavor.server.task.internal.service.TaskService;
import com.yavor.server.team.internal.dto.request.CreateTeamRequest;
import com.yavor.server.team.internal.repository.TeamRepository;
import com.yavor.server.team.internal.service.TeamService;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class AdminControllerTests {

    private static final String USERS_URL = "/api/v1/admin/users";
    private static final String METRICS_URL = "/api/v1/admin/metrics";
    private static final String PASSWORD = "Password123";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AuthService authService;

    @Autowired
    private AuthAdminApi authAdminApi;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshSessionService refreshSessionService;

    @Autowired
    private TeamService teamService;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private TaskService taskService;

    @Autowired
    private ChatMessageService chatMessageService;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private NotificationApi notificationApi;

    private MockMvc mockMvc;
    private final List<UUID> createdUsers = new ArrayList<>();
    private final List<UUID> createdTeams = new ArrayList<>();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @AfterEach
    void cleanUp() {
        createdTeams.forEach(teamRepository::deleteById);
        createdUsers.forEach(userRepository::deleteById);
    }

    @Test
    void restrictsEveryAdminEndpointToAdministrators() throws Exception {
        TestUser admin = createUser(SystemRole.ADMIN, true, true);
        TestUser member = createUser(SystemRole.USER, true, true);

        mockMvc.perform(get(USERS_URL)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(METRICS_URL)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(userUrl(member.id()))).andExpect(status().isUnauthorized());
        mockMvc.perform(patch(userUrl(member.id()) + "/role").contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMIN\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch(userUrl(member.id()) + "/activity").contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get(USERS_URL).header(HttpHeaders.AUTHORIZATION, bearer(member))).andExpect(status().isForbidden());
        mockMvc.perform(get(METRICS_URL).header(HttpHeaders.AUTHORIZATION, bearer(member))).andExpect(status().isForbidden());
        mockMvc.perform(get(userUrl(admin.id())).header(HttpHeaders.AUTHORIZATION, bearer(member))).andExpect(status().isForbidden());
        updateRole(member, admin.id(), "USER").andExpect(status().isForbidden());
        updateActivity(member, admin.id(), false).andExpect(status().isForbidden());

        mockMvc.perform(get(userUrl(member.id())).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.systemRole").value("USER"))
                .andExpect(jsonPath("$.activeSessions").value(1))
                .andExpect(jsonPath("$.lastSessionActivityAt").isString())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.tokenHash").doesNotExist());
        mockMvc.perform(get(METRICS_URL).header(HttpHeaders.AUTHORIZATION, bearer(admin))).andExpect(status().isOk());
    }

    @Test
    void searchesFiltersSortsAndPaginatesUsers() throws Exception {
        TestUser admin = createUser(SystemRole.ADMIN, true, true);
        String prefix = "search-" + UUID.randomUUID();
        TestUser first = createUser(prefix + "-a@example.com", "Search", prefix, SystemRole.USER, true, true);
        TestUser second = createUser(prefix + "-b@example.com", "Search", prefix, SystemRole.USER, false, true);
        TestUser third = createUser(prefix + "-c@example.com", "Search", prefix, SystemRole.USER, true, false);

        mockMvc.perform(get(USERS_URL).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .param("search", prefix.toUpperCase()).param("role", "USER").param("sortBy", "EMAIL").param("direction", "ASC").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.items[0].userId").value(first.id().toString()));

        mockMvc.perform(get(USERS_URL).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .param("search", "Search " + prefix).param("sortBy", "EMAIL").param("direction", "ASC").param("size", "1").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].userId").value(second.id().toString()));

        mockMvc.perform(get(USERS_URL).header(HttpHeaders.AUTHORIZATION, bearer(admin)).param("search", prefix).param("active", "false"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].userId").value(second.id().toString()));

        mockMvc.perform(get(USERS_URL).header(HttpHeaders.AUTHORIZATION, bearer(admin)).param("search", prefix).param("emailVerified", "false"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].userId").value(third.id().toString()));

        mockMvc.perform(get(USERS_URL).header(HttpHeaders.AUTHORIZATION, bearer(admin)).param("search", prefix).param("role", "ADMIN"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get(USERS_URL).header(HttpHeaders.AUTHORIZATION, bearer(admin)).param("search", prefix + "%"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void deactivatesAccountsAndRevokesSessionsPermanentlyUntilNewLogin() throws Exception {
        TestUser admin = createUser(SystemRole.ADMIN, true, true);
        TestUser user = createUser(SystemRole.USER, true, true);

        updateActivity(admin, user.id(), false).andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false)).andExpect(jsonPath("$.activeSessions").value(0));
        mockMvc.perform(get("/api/v1/profile").header(HttpHeaders.AUTHORIZATION, bearer(user))).andExpect(status().isUnauthorized());
        assertThatThrownBy(() -> authService.loginUser(new LoginRequest(user.email(), PASSWORD))).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> refreshSessionService.refresh(user.tokens().refreshToken())).isInstanceOf(InvalidSessionException.class);

        updateActivity(admin, user.id(), true).andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true)).andExpect(jsonPath("$.activeSessions").value(0));
        mockMvc.perform(get("/api/v1/profile").header(HttpHeaders.AUTHORIZATION, bearer(user))).andExpect(status().isUnauthorized());
        assertThatThrownBy(() -> refreshSessionService.refresh(user.tokens().refreshToken())).isInstanceOf(InvalidSessionException.class);
        TestUser reactivated = login(user);
        mockMvc.perform(get("/api/v1/profile").header(HttpHeaders.AUTHORIZATION, bearer(reactivated))).andExpect(status().isOk());
    }

    @Test
    void promotesAndDemotesUsersAndRevokesSessionsOnRoleChanges() throws Exception {
        TestUser admin = createUser(SystemRole.ADMIN, true, true);
        TestUser user = createUser(SystemRole.USER, true, true);

        updateRole(admin, user.id(), "ADMIN").andExpect(status().isOk())
                .andExpect(jsonPath("$.systemRole").value("ADMIN")).andExpect(jsonPath("$.activeSessions").value(0));
        mockMvc.perform(get(USERS_URL).header(HttpHeaders.AUTHORIZATION, bearer(user))).andExpect(status().isUnauthorized());
        assertThatThrownBy(() -> refreshSessionService.refresh(user.tokens().refreshToken())).isInstanceOf(InvalidSessionException.class);

        TestUser promoted = login(user);
        mockMvc.perform(get(METRICS_URL).header(HttpHeaders.AUTHORIZATION, bearer(promoted))).andExpect(status().isOk());

        updateRole(admin, user.id(), "USER").andExpect(status().isOk()).andExpect(jsonPath("$.systemRole").value("USER"));
        mockMvc.perform(get(METRICS_URL).header(HttpHeaders.AUTHORIZATION, bearer(promoted))).andExpect(status().isUnauthorized());
        TestUser demoted = login(user);
        mockMvc.perform(get(METRICS_URL).header(HttpHeaders.AUTHORIZATION, bearer(demoted))).andExpect(status().isForbidden());
    }

    @Test
    void leavesSessionsActiveWhenAccountChangesAreIdempotent() throws Exception {
        TestUser admin = createUser(SystemRole.ADMIN, true, true);
        TestUser user = createUser(SystemRole.USER, true, true);

        updateRole(admin, user.id(), "USER").andExpect(status().isOk()).andExpect(jsonPath("$.activeSessions").value(1));
        updateActivity(admin, user.id(), true).andExpect(status().isOk()).andExpect(jsonPath("$.activeSessions").value(1));
        mockMvc.perform(get("/api/v1/profile").header(HttpHeaders.AUTHORIZATION, bearer(user))).andExpect(status().isOk());
    }

    @Test
    void rejectsSelfChangesIneligiblePromotionsAndInvalidRequests() throws Exception {
        TestUser admin = createUser(SystemRole.ADMIN, true, true);
        TestUser inactive = createUser(SystemRole.USER, false, true);
        TestUser unverified = createUser(SystemRole.USER, true, false);

        updateRole(admin, admin.id(), "USER").andExpect(status().isForbidden());
        updateActivity(admin, admin.id(), false).andExpect(status().isForbidden());
        updateRole(admin, inactive.id(), "ADMIN").andExpect(status().isBadRequest());
        updateRole(admin, unverified.id(), "ADMIN").andExpect(status().isBadRequest());
        updateRole(admin, UUID.randomUUID(), "ADMIN").andExpect(status().isNotFound());
        updateActivity(admin, UUID.randomUUID(), true).andExpect(status().isNotFound());
        mockMvc.perform(get(userUrl(UUID.randomUUID())).header(HttpHeaders.AUTHORIZATION, bearer(admin))).andExpect(status().isNotFound());
        mockMvc.perform(get(USERS_URL).header(HttpHeaders.AUTHORIZATION, bearer(admin)).param("size", "101")).andExpect(status().isBadRequest());
        mockMvc.perform(get(USERS_URL).header(HttpHeaders.AUTHORIZATION, bearer(admin)).param("page", "-1")).andExpect(status().isBadRequest());
        mockMvc.perform(get(USERS_URL).header(HttpHeaders.AUTHORIZATION, bearer(admin)).param("sortBy", "passwordHash")).andExpect(status().isBadRequest());
        mockMvc.perform(patch(userUrl(inactive.id()) + "/role").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch(userUrl(inactive.id()) + "/activity").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void aggregatesSystemMetricsAcrossModules() throws Exception {
        TestUser admin = createUser(SystemRole.ADMIN, true, true);
        AdminMetricsResponse before = getMetrics(admin);
        TestUser user = createUser(SystemRole.USER, true, true);
        UUID teamId = teamService.createTeam(user.id(), new CreateTeamRequest("Metrics team", null)).teamId();
        createdTeams.add(teamId);

        UUID completedTask = taskService.createTask(teamId, user.id(), new CreateTaskRequest("Completed task", null, null, null, null)).taskId();
        taskService.updateTaskStatus(teamId, completedTask, user.id(), new UpdateTaskStatusRequest(TaskStatus.DONE));
        taskService.createTask(teamId, user.id(), new CreateTaskRequest("Overdue task", null, null, Instant.now().minusSeconds(60), user.id()));
        chatMessageService.sendMessage(teamId, user.id(), new ChatMessageRequest("Hello"));
        UUID deleted = chatMessageService.sendMessage(teamId, user.id(), new ChatMessageRequest("Deleted")).messageId();
        chatMessageService.deleteMessage(teamId, deleted, user.id());

        AdminMetricsResponse after = getMetrics(admin);
        assertThat(after.users().totalUsers()).isEqualTo(before.users().totalUsers() + 1);
        assertThat(after.users().activeUsers()).isEqualTo(before.users().activeUsers() + 1);
        assertThat(after.users().verifiedUsers()).isEqualTo(before.users().verifiedUsers() + 1);
        assertThat(after.users().activeSessions()).isEqualTo(before.users().activeSessions() + 1);
        assertThat(after.teams().totalTeams()).isEqualTo(before.teams().totalTeams() + 1);
        assertThat(after.teams().totalMemberships()).isEqualTo(before.teams().totalMemberships() + 1);
        assertThat(after.tasks().totalTasks()).isEqualTo(before.tasks().totalTasks() + 2);
        assertThat(after.tasks().completedTasks()).isEqualTo(before.tasks().completedTasks() + 1);
        assertThat(after.tasks().openTasks()).isEqualTo(before.tasks().openTasks() + 1);
        assertThat(after.tasks().overdueTasks()).isEqualTo(before.tasks().overdueTasks() + 1);
        assertThat(after.chat().totalMessages()).isEqualTo(before.chat().totalMessages() + 1);
        assertThat(after.chat().messagesLast24Hours()).isEqualTo(before.chat().messagesLast24Hours() + 1);
        assertThat(after.notifications().sent()).isEqualTo(before.notifications().sent() + 1);
        assertThat(after.notifications().pending()).isEqualTo(before.notifications().pending() + 1);
        assertThat(after.system().uptimeSeconds()).isNotNegative();
        assertThat(after.system().heapUsedBytes()).isPositive();
        assertThat(after.system().availableProcessors()).isPositive();
    }

    @Test
    void preventsConcurrentAdministrativeChangesFromRemovingBothAdministrators() throws Exception {
        TestUser first = createUser(SystemRole.ADMIN, true, true);
        TestUser second = createUser(SystemRole.ADMIN, true, true);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Boolean> firstChange = executor.submit(() -> tryDemote(first.id(), second.id(), start));
            Future<Boolean> secondChange = executor.submit(() -> tryDemote(second.id(), first.id(), start));
            start.countDown();

            assertThat(List.of(firstChange.get(15, TimeUnit.SECONDS), secondChange.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        }

        List<SystemRole> roles = userRepository.findAllById(List.of(first.id(), second.id())).stream().map(User::getSystemRole).toList();
        assertThat(roles).containsExactlyInAnyOrder(SystemRole.ADMIN, SystemRole.USER);
    }

    private boolean tryDemote(UUID administratorId, UUID targetUserId, CountDownLatch start) throws InterruptedException {
        start.await();
        try {
            authAdminApi.updateRole(administratorId, targetUserId, SystemRole.USER);
            return true;
        } catch (AccessDeniedException exception) {
            return false;
        }
    }

    private TestUser createUser(SystemRole role, boolean active, boolean verified) {
        return createUser(UUID.randomUUID() + "@example.com", "Test", "User", role, active, verified);
    }

    private TestUser createUser(String email, String firstName, String lastName, SystemRole role, boolean active, boolean verified) {
        authService.registerUser(new RegisterRequest(firstName, lastName, email, PASSWORD));
        User user = userRepository.findByEmail(email).orElseThrow();
        createdUsers.add(user.getId());

        if (verified) {
            ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
            verify(notificationApi).sendVerificationEmail(eq(email), captor.capture(), eq(10L));
            authService.verifyEmail(new VerifyEmailRequest(email, captor.getValue()));
            user = userRepository.findByEmail(email).orElseThrow();
        }

        user.setSystemRole(role);
        user.setActive(active);
        userRepository.saveAndFlush(user);

        TestUser testUser = new TestUser(user.getId(), email, null);
        return active && verified ? login(testUser) : testUser;
    }

    private TestUser login(TestUser user) {
        return new TestUser(user.id(), user.email(), authService.loginUser(new LoginRequest(user.email(), PASSWORD)));
    }

    private AdminMetricsResponse getMetrics(TestUser administrator) throws Exception {
        MvcResult result = mockMvc.perform(get(METRICS_URL).header(HttpHeaders.AUTHORIZATION, bearer(administrator)))
                .andExpect(status().isOk()).andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), AdminMetricsResponse.class);
    }

    private ResultActions updateRole(TestUser administrator, UUID userId, String role) throws Exception {
        return mockMvc.perform(patch(userUrl(userId) + "/role").header(HttpHeaders.AUTHORIZATION, bearer(administrator))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"role":"%s"}
                        """.formatted(role)));
    }

    private ResultActions updateActivity(TestUser administrator, UUID userId, boolean active) throws Exception {
        return mockMvc.perform(patch(userUrl(userId) + "/activity").header(HttpHeaders.AUTHORIZATION, bearer(administrator))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"active":%s}
                        """.formatted(active)));
    }

    private String userUrl(UUID userId) {
        return USERS_URL + "/" + userId;
    }

    private String bearer(TestUser user) {
        return "Bearer " + user.tokens().response().accessToken();
    }

    private record TestUser(UUID id, String email, RefreshSessionService.SessionTokens tokens) {
    }
}
