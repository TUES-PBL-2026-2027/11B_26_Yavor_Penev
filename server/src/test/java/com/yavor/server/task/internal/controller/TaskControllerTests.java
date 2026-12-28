package com.yavor.server.task.internal.controller;

import com.yavor.server.auth.internal.dto.request.LoginRequest;
import com.yavor.server.auth.internal.dto.request.RegisterRequest;
import com.yavor.server.auth.internal.dto.request.VerifyEmailRequest;
import com.yavor.server.auth.internal.repository.UserRepository;
import com.yavor.server.auth.internal.service.AuthService;
import com.yavor.server.notification.api.NotificationApi;
import com.yavor.server.task.api.TaskApi;
import com.yavor.server.task.api.TaskPriority;
import com.yavor.server.task.api.TaskStatus;
import com.yavor.server.task.api.TaskSummary;
import com.yavor.server.task.event.TaskAssignmentChangedEvent;
import com.yavor.server.task.event.TaskDeadlineChangedEvent;
import com.yavor.server.task.event.TaskDeletedEvent;
import com.yavor.server.task.event.TaskStatusChangedEvent;
import com.yavor.server.task.internal.dto.request.ConfigureKanbanRequest;
import com.yavor.server.task.internal.dto.request.CreateTaskRequest;
import com.yavor.server.task.internal.dto.response.TaskResponse;
import com.yavor.server.task.internal.entity.Task;
import com.yavor.server.task.internal.repository.TaskRepository;
import com.yavor.server.task.internal.repository.TeamTaskStatusRepository;
import com.yavor.server.team.internal.dto.response.TeamInvitationResponse;
import com.yavor.server.team.internal.dto.response.TeamResponse;
import com.yavor.server.team.internal.repository.TeamRepository;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@RecordApplicationEvents
class TaskControllerTests {

    private static final String TEAMS_URL = "/api/v1/teams";
    private static final String MY_TASKS_URL = "/api/v1/tasks/me";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TeamTaskStatusRepository teamTaskStatusRepository;

    @Autowired
    private TaskApi taskApi;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApplicationEvents applicationEvents;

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
    void returnsAggregatedStatisticsOnlyToTeamMembers() throws Exception {
        TestUser owner = createUser();
        TestUser member = createUser();
        TestUser outsider = createUser();
        UUID teamId = createTeam(owner);
        UUID otherTeamId = createTeam(owner);
        inviteMember(owner, teamId, member);
        String url = tasksUrl(teamId) + "/statistics";
        mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.completed").value(0)).andExpect(jsonPath("$.overdue").value(0));
        Instant past = Instant.now().minusSeconds(3600);
        createTask(owner, teamId, "Open task", null, null, past, member.id());
        createTask(owner, teamId, "Unassigned task", null, null, null, null);
        TaskResponse done = createTask(owner, teamId, "Completed task", null, null, past, member.id());
        changeStatus(owner, teamId, done.taskId(), TaskStatus.DONE).andExpect(status().isOk());
        createTask(owner, otherTeamId, "Other team task", null, null, past, null);
        mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.completed").value(1)).andExpect(jsonPath("$.overdue").value(1))
                .andExpect(jsonPath("$.counts.length()").value(3));
        mockMvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, bearer(outsider)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
    }

    @Test
    void initializesDefaultStatusesForNewTeams() throws Exception {
        TestUser owner = createUser();
        UUID teamId = createTeam(owner);

        mockMvc.perform(get(kanbanUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabledStatuses[0]").value("TODO"))
                .andExpect(jsonPath("$.enabledStatuses[1]").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.enabledStatuses[2]").value("DONE"))
                .andExpect(jsonPath("$.enabledStatuses.length()").value(3))
                .andExpect(jsonPath("$.availableStatuses.length()").value(6));

        assertThat(teamTaskStatusRepository.findAllByTeamId(teamId)).hasSize(3);
    }

    @Test
    void onlyOwnerCanConfigureKanbanAndCannotDisableOccupiedOrMandatoryStatuses() throws Exception {
        TestUser owner = createUser();
        TestUser manager = createUser();
        TestUser member = createUser();
        UUID teamId = createTeam(owner);
        inviteMember(owner, teamId, manager);
        inviteMember(owner, teamId, member);
        promoteManager(owner, teamId, manager);

        configure(owner, teamId, List.of(TaskStatus.TODO, TaskStatus.DONE, TaskStatus.IN_TESTS, TaskStatus.IN_PROGRESS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabledStatuses[2]").value("IN_TESTS"));
        configure(manager, teamId, List.of(TaskStatus.TODO, TaskStatus.DONE)).andExpect(status().isForbidden());
        configure(member, teamId, List.of(TaskStatus.TODO, TaskStatus.DONE)).andExpect(status().isForbidden());
        configure(owner, teamId, List.of(TaskStatus.IN_PROGRESS, TaskStatus.DONE)).andExpect(status().isBadRequest());
        configure(owner, teamId, List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS)).andExpect(status().isBadRequest());
        configure(owner, teamId, List.of(TaskStatus.TODO, TaskStatus.APPROVED, TaskStatus.DONE)).andExpect(status().isBadRequest());

        TaskResponse task = createTask(owner, teamId, "Test task", null, null, null, member.id());
        changeStatus(member, teamId, task.taskId(), TaskStatus.IN_TESTS).andExpect(status().isOk());
        configure(owner, teamId, List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.IN_REVIEW, TaskStatus.APPROVED, TaskStatus.DONE))
                .andExpect(status().isConflict());

        assertThat(teamTaskStatusRepository.findAllByTeamId(teamId)).extracting(status -> status.getId().getStatus())
                .containsExactlyInAnyOrder(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.IN_TESTS, TaskStatus.DONE);

        changeStatus(member, teamId, task.taskId(), TaskStatus.IN_PROGRESS).andExpect(status().isOk());
        configure(owner, teamId, List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.DONE))
                .andExpect(status().isOk());
        changeStatus(owner, teamId, task.taskId(), TaskStatus.IN_TESTS).andExpect(status().isBadRequest());
    }

    @Test
    void createsReadsUpdatesAndDeletesTasksWithPartialUpdates() throws Exception {
        TestUser owner = createUser();
        UUID teamId = createTeam(owner);
        Instant deadline = Instant.now().plusSeconds(86400).truncatedTo(ChronoUnit.SECONDS);
        TaskResponse created = createTask(owner, teamId, "  Initial task  ", "Initial description", null, deadline, null);
        UUID taskId = created.taskId();

        assertThat(created.title()).isEqualTo("Initial task");
        assertThat(created.status()).isEqualTo(TaskStatus.TODO);
        assertThat(created.priority()).isEqualTo(TaskPriority.MEDIUM);
        assertThat(created.createdByUserId()).isEqualTo(owner.id());

        mockMvc.perform(get(taskUrl(teamId, taskId)).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Initial task"));

        updateTask(owner, teamId, taskId, """
                {"title":"  Updated title  ","priority":"HIGH"}
                """).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated title"))
                .andExpect(jsonPath("$.description").value("Initial description"))
                .andExpect(jsonPath("$.priority").value("HIGH"));

        assertThat(taskRepository.findById(taskId).orElseThrow().getDueAt()).isEqualTo(deadline);

        updateTask(owner, teamId, taskId, """
                {"description":"","clearDeadline":true}
                """).andExpect(status().isOk());
        Task task = taskRepository.findById(taskId).orElseThrow();
        assertThat(task.getDescription()).isNull();
        assertThat(task.getDueAt()).isNull();

        mockMvc.perform(delete(taskUrl(teamId, taskId)).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());
        assertThat(taskApi.findTaskById(taskId)).isEmpty();
        mockMvc.perform(get(taskUrl(teamId, taskId)).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNotFound());
    }

    @Test
    void enforcesTaskRolesAndTeamBoundaries() throws Exception {
        TestUser owner = createUser();
        TestUser manager = createUser();
        TestUser member = createUser();
        TestUser otherMember = createUser();
        TestUser outsider = createUser();
        UUID teamId = createTeam(owner);
        UUID otherTeamId = createTeam(owner);
        inviteMember(owner, teamId, manager);
        inviteMember(owner, teamId, member);
        inviteMember(owner, teamId, otherMember);
        promoteManager(owner, teamId, manager);
        TaskResponse task = createTask(manager, teamId, "Manager task", null, TaskPriority.HIGH, null, member.id());
        UUID taskId = task.taskId();

        assertThat(task.createdByUserId()).isEqualTo(manager.id());
        createTaskRequest(member, teamId, "Forbidden", null, null, null, null).andExpect(status().isForbidden());
        createTaskRequest(owner, teamId, "Invalid assignee", null, null, null, outsider.id()).andExpect(status().isBadRequest());
        updateTask(member, teamId, taskId, "{\"title\":\"Forbidden\"}").andExpect(status().isForbidden());
        assignTask(member, teamId, taskId, otherMember.id()).andExpect(status().isForbidden());
        assignTask(manager, teamId, taskId, outsider.id()).andExpect(status().isBadRequest());
        mockMvc.perform(delete(taskUrl(teamId, taskId)).header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get(tasksUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get(tasksUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(outsider)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(taskUrl(otherTeamId, taskId)).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNotFound());

        changeStatus(otherMember, teamId, taskId, TaskStatus.IN_PROGRESS).andExpect(status().isForbidden());
        changeStatus(member, teamId, taskId, TaskStatus.IN_PROGRESS).andExpect(status().isOk());
        updateTask(manager, teamId, taskId, "{\"title\":\"Manager updated task\"}").andExpect(status().isOk());
        assignTask(manager, teamId, taskId, otherMember.id()).andExpect(status().isOk());
        assertThat(taskRepository.findById(taskId).orElseThrow().getAssigneeUserId()).isEqualTo(otherMember.id());
        changeStatus(member, teamId, taskId, TaskStatus.DONE).andExpect(status().isForbidden());
        changeStatus(otherMember, teamId, taskId, TaskStatus.DONE).andExpect(status().isOk());
        mockMvc.perform(delete(taskUrl(teamId, taskId)).header(HttpHeaders.AUTHORIZATION, bearer(manager)))
                .andExpect(status().isNoContent());
    }

    @Test
    void requiresApprovalBeforeDoneWhenApprovedColumnIsEnabled() throws Exception {
        TestUser owner = createUser();
        TestUser manager = createUser();
        TestUser member = createUser();
        UUID teamId = createTeam(owner);
        inviteMember(owner, teamId, manager);
        inviteMember(owner, teamId, member);
        promoteManager(owner, teamId, manager);
        UUID taskId = createTask(owner, teamId, "Approval task", null, null, null, member.id()).taskId();

        approve(owner, teamId, taskId).andExpect(status().isBadRequest());
        configure(owner, teamId, List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.IN_REVIEW, TaskStatus.APPROVED, TaskStatus.DONE))
                .andExpect(status().isOk());
        configure(owner, teamId, List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.APPROVED, TaskStatus.DONE))
                .andExpect(status().isBadRequest());
        changeStatus(owner, teamId, taskId, TaskStatus.DONE).andExpect(status().isConflict());
        changeStatus(member, teamId, taskId, TaskStatus.IN_PROGRESS).andExpect(status().isOk());
        approve(manager, teamId, taskId).andExpect(status().isBadRequest());
        changeStatus(owner, teamId, taskId, TaskStatus.APPROVED).andExpect(status().isBadRequest());
        changeStatus(member, teamId, taskId, TaskStatus.IN_REVIEW).andExpect(status().isOk());
        approve(member, teamId, taskId).andExpect(status().isForbidden());
        changeStatus(member, teamId, taskId, TaskStatus.APPROVED).andExpect(status().isForbidden());
        approve(manager, teamId, taskId).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        changeStatus(member, teamId, taskId, TaskStatus.DONE).andExpect(status().isOk());
        approve(manager, teamId, taskId).andExpect(status().isBadRequest());

        changeStatus(member, teamId, taskId, TaskStatus.TODO).andExpect(status().isOk());
        changeStatus(member, teamId, taskId, TaskStatus.DONE).andExpect(status().isConflict());
        changeStatus(owner, teamId, taskId, TaskStatus.APPROVED).andExpect(status().isBadRequest());
        changeStatus(member, teamId, taskId, TaskStatus.IN_REVIEW).andExpect(status().isOk());
        changeStatus(owner, teamId, taskId, TaskStatus.APPROVED).andExpect(status().isOk());
        changeStatus(member, teamId, taskId, TaskStatus.DONE).andExpect(status().isOk());
    }

    @Test
    void searchesFiltersSortsAndPaginatesTeamAndPersonalTasks() throws Exception {
        TestUser owner = createUser();
        TestUser member = createUser();
        UUID teamId = createTeam(owner);
        UUID secondTeamId = createTeam(owner);
        inviteMember(owner, teamId, member);
        inviteMember(owner, secondTeamId, member);
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant past = now.minusSeconds(86400);
        Instant future = now.plusSeconds(86400);

        TaskResponse high = createTask(owner, teamId, "Review API 100%", "Technical review", TaskPriority.HIGH, past, member.id());
        TaskResponse low = createTask(owner, teamId, "Build UI", null, TaskPriority.LOW, future, member.id());
        TaskResponse unassigned = createTask(owner, teamId, "Review docs", null, TaskPriority.MEDIUM, null, null);
        TaskResponse done = createTask(owner, teamId, "Completed task", null, TaskPriority.MEDIUM, past, member.id());
        TaskResponse other = createTask(owner, secondTeamId, "Other team", null, TaskPriority.MEDIUM, future, member.id());
        changeStatus(owner, teamId, done.taskId(), TaskStatus.DONE).andExpect(status().isOk());

        mockMvc.perform(get(tasksUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(member)).param("search", "review"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get(tasksUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(member)).param("search", "%"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].taskId").value(high.taskId().toString()));
        mockMvc.perform(get(tasksUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(member))
                        .param("priority", "HIGH").param("overdue", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].overdue").value(true));
        mockMvc.perform(get(tasksUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(member))
                        .param("status", "DONE").param("overdue", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get(tasksUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(member)).param("unassigned", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].taskId").value(unassigned.taskId().toString()));
        mockMvc.perform(get(tasksUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(member))
                        .param("assigneeUserId", member.id().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(3));
        mockMvc.perform(get(tasksUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(member))
                        .param("sortBy", "PRIORITY").param("direction", "DESC").param("page", "0").param("size", "2"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.items[1].priority").value("MEDIUM"));
        mockMvc.perform(get(tasksUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(member))
                        .param("sortBy", "DUE_AT").param("direction", "ASC"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[3].taskId").value(unassigned.taskId().toString()));
        mockMvc.perform(get(tasksUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(member))
                        .param("dueFrom", now.toString()).param("dueTo", future.plusSeconds(1).toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].taskId").value(low.taskId().toString()));

        mockMvc.perform(get(MY_TASKS_URL).header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(4));
        mockMvc.perform(get(MY_TASKS_URL).header(HttpHeaders.AUTHORIZATION, bearer(member))
                        .param("teamId", secondTeamId.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].taskId").value(other.taskId().toString()));
        mockMvc.perform(get(MY_TASKS_URL).header(HttpHeaders.AUTHORIZATION, bearer(member)).param("overdue", "true"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get(MY_TASKS_URL).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));

        assertThat(taskApi.findAssignedTasksDueBetween(now, future.plusSeconds(1))).extracting(TaskSummary::taskId)
                .contains(low.taskId(), other.taskId()).doesNotContain(done.taskId(), unassigned.taskId());
        assertThat(taskApi.findOverdueAssignedTasks(now)).extracting(TaskSummary::taskId)
                .contains(high.taskId()).doesNotContain(done.taskId());
    }

    @Test
    void unassignsTasksWhenMembersLeaveOrAreRemovedAndDeletesTasksWithTeam() throws Exception {
        TestUser owner = createUser();
        TestUser firstMember = createUser();
        TestUser secondMember = createUser();
        UUID teamId = createTeam(owner);
        inviteMember(owner, teamId, firstMember);
        inviteMember(owner, teamId, secondMember);
        UUID firstTask = createTask(owner, teamId, "First task", null, null, null, firstMember.id()).taskId();
        UUID secondTask = createTask(owner, teamId, "Second task", null, null, null, secondMember.id()).taskId();

        mockMvc.perform(post(TEAMS_URL + "/" + teamId + "/leave").header(HttpHeaders.AUTHORIZATION, bearer(firstMember)))
                .andExpect(status().isNoContent());
        assertThat(taskRepository.findById(firstTask).orElseThrow().getAssigneeUserId()).isNull();

        mockMvc.perform(delete(TEAMS_URL + "/" + teamId + "/members/" + secondMember.id())
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());
        assertThat(taskRepository.findById(secondTask).orElseThrow().getAssigneeUserId()).isNull();

        mockMvc.perform(get(MY_TASKS_URL).header(HttpHeaders.AUTHORIZATION, bearer(firstMember)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(delete(TEAMS_URL + "/" + teamId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());
        assertThat(taskRepository.findById(firstTask)).isEmpty();
        assertThat(taskRepository.findById(secondTask)).isEmpty();
        assertThat(teamTaskStatusRepository.findAllByTeamId(teamId)).isEmpty();
    }

    @Test
    void publishesTaskEventsForNotificationModule() throws Exception {
        TestUser owner = createUser();
        TestUser member = createUser();
        UUID teamId = createTeam(owner);
        inviteMember(owner, teamId, member);
        Instant firstDeadline = Instant.now().plusSeconds(3600).truncatedTo(ChronoUnit.SECONDS);
        Instant newDeadline = firstDeadline.plusSeconds(3600);
        UUID taskId = createTask(owner, teamId, "Event task", null, null, firstDeadline, member.id()).taskId();

        assignTask(owner, teamId, taskId, owner.id()).andExpect(status().isOk());
        assignTask(owner, teamId, taskId, owner.id()).andExpect(status().isOk());
        updateTask(owner, teamId, taskId, "{\"dueAt\":\"" + newDeadline + "\"}").andExpect(status().isOk());
        changeStatus(owner, teamId, taskId, TaskStatus.IN_PROGRESS).andExpect(status().isOk());
        mockMvc.perform(delete(taskUrl(teamId, taskId) + "/assignee").header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete(taskUrl(teamId, taskId)).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());

        assertThat(applicationEvents.stream(TaskAssignmentChangedEvent.class).filter(event -> event.taskId().equals(taskId)).toList())
                .containsExactly(new TaskAssignmentChangedEvent(taskId, teamId, null, member.id()),
                        new TaskAssignmentChangedEvent(taskId, teamId, member.id(), owner.id()),
                        new TaskAssignmentChangedEvent(taskId, teamId, owner.id(), null));
        assertThat(applicationEvents.stream(TaskDeadlineChangedEvent.class).filter(event -> event.taskId().equals(taskId)).toList())
                .containsExactly(new TaskDeadlineChangedEvent(taskId, teamId, owner.id(), firstDeadline, newDeadline));
        assertThat(applicationEvents.stream(TaskStatusChangedEvent.class).filter(event -> event.taskId().equals(taskId)).toList())
                .containsExactly(new TaskStatusChangedEvent(taskId, teamId, TaskStatus.TODO, TaskStatus.IN_PROGRESS));
        assertThat(applicationEvents.stream(TaskDeletedEvent.class).filter(event -> event.taskId().equals(taskId)).toList())
                .containsExactly(new TaskDeletedEvent(taskId, teamId));
    }

    @Test
    void serializesTaskAssignmentWithMemberLeavingTheTeam() throws Exception {
        TestUser owner = createUser();
        TestUser member = createUser();
        UUID teamId = createTeam(owner);
        inviteMember(owner, teamId, member);
        UUID taskId = createTask(owner, teamId, "Concurrent assignment", null, null, null, null).taskId();
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Integer> assignment = executor.submit(() -> {
                start.await();
                return assignTask(owner, teamId, taskId, member.id()).andReturn().getResponse().getStatus();
            });
            Future<Integer> leaving = executor.submit(() -> {
                start.await();
                return mockMvc.perform(post(TEAMS_URL + "/" + teamId + "/leave")
                                .header(HttpHeaders.AUTHORIZATION, bearer(member)))
                        .andReturn().getResponse().getStatus();
            });
            start.countDown();

            assertThat(assignment.get(15, TimeUnit.SECONDS)).isIn(200, 400);
            assertThat(leaving.get(15, TimeUnit.SECONDS)).isEqualTo(204);
        }

        assertThat(taskRepository.findById(taskId).orElseThrow().getAssigneeUserId()).isNull();
    }

    @Test
    void serializesStatusChangesWithKanbanConfiguration() throws Exception {
        TestUser owner = createUser();
        UUID teamId = createTeam(owner);
        configure(owner, teamId, List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.IN_TESTS, TaskStatus.DONE))
                .andExpect(status().isOk());
        UUID taskId = createTask(owner, teamId, "Concurrent status change", null, null, null, null).taskId();
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Integer> moving = executor.submit(() -> {
                start.await();
                return changeStatus(owner, teamId, taskId, TaskStatus.IN_TESTS).andReturn().getResponse().getStatus();
            });
            Future<Integer> disabling = executor.submit(() -> {
                start.await();
                return configure(owner, teamId, List.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.DONE))
                        .andReturn().getResponse().getStatus();
            });
            start.countDown();

            int moveStatus = moving.get(15, TimeUnit.SECONDS);
            int disableStatus = disabling.get(15, TimeUnit.SECONDS);

            if (moveStatus == 200) {
                assertThat(disableStatus).isEqualTo(409);
            } else {
                assertThat(moveStatus).isEqualTo(400);
                assertThat(disableStatus).isEqualTo(200);
            }
        }

        TaskStatus currentStatus = taskRepository.findById(taskId).orElseThrow().getStatus();
        assertThat(teamTaskStatusRepository.findAllByTeamId(teamId))
                .extracting(status -> status.getId().getStatus()).contains(currentStatus);
    }

    @Test
    void rejectsUnauthenticatedAndInvalidTaskRequests() throws Exception {
        mockMvc.perform(get(MY_TASKS_URL)).andExpect(status().isUnauthorized());
        TestUser owner = createUser();
        UUID teamId = createTeam(owner);
        mockMvc.perform(get(tasksUrl(teamId))).andExpect(status().isUnauthorized());
        createTaskRequest(owner, teamId, " ", null, null, null, null).andExpect(status().isBadRequest());
        UUID taskId = createTask(owner, teamId, "Valid task", null, null, null, null).taskId();

        updateTask(owner, teamId, taskId, "{}").andExpect(status().isBadRequest());
        updateTask(owner, teamId, taskId, "{\"title\":\" \"}").andExpect(status().isBadRequest());
        updateTask(owner, teamId, taskId, "{\"dueAt\":\"2030-01-01T10:00:00Z\",\"clearDeadline\":true}")
                .andExpect(status().isBadRequest());
        mockMvc.perform(get(tasksUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(owner)).param("size", "101"))
                .andExpect(status().isBadRequest());
    }

    private TestUser createUser() {
        String email = "task-test-" + UUID.randomUUID() + "@example.com";
        authService.registerUser(new RegisterRequest("Test", "User", email, "Password123"));
        UUID userId = userRepository.findByEmail(email).orElseThrow().getId();
        createdUsers.add(userId);
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(notificationApi).sendVerificationEmail(eq(email), captor.capture(), eq(10L));
        authService.verifyEmail(new VerifyEmailRequest(email, captor.getValue()));

        String accessToken = authService.loginUser(new LoginRequest(email, "Password123")).response().accessToken();
        return new TestUser(userId, email, accessToken);
    }

    private UUID createTeam(TestUser owner) throws Exception {
        MvcResult result = mockMvc.perform(post(TEAMS_URL).header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Task Team\"}"))
                .andExpect(status().isCreated()).andReturn();
        UUID teamId = objectMapper.readValue(result.getResponse().getContentAsString(), TeamResponse.class).teamId();
        createdTeams.add(teamId);
        return teamId;
    }

    private void inviteMember(TestUser owner, UUID teamId, TestUser recipient) throws Exception {
        MvcResult result = mockMvc.perform(post(TEAMS_URL + "/" + teamId + "/invitations")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"" + recipient.email() + "\"}"))
                .andExpect(status().isCreated()).andReturn();
        UUID invitationId = objectMapper.readValue(result.getResponse().getContentAsString(), TeamInvitationResponse.class).invitationId();

        mockMvc.perform(post("/api/v1/team-invitations/" + invitationId + "/accept")
                        .header(HttpHeaders.AUTHORIZATION, bearer(recipient)))
                .andExpect(status().isOk());
    }

    private void promoteManager(TestUser owner, UUID teamId, TestUser member) throws Exception {
        mockMvc.perform(patch(TEAMS_URL + "/" + teamId + "/members/" + member.id() + "/role")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"MANAGER\"}"))
                .andExpect(status().isOk());
    }

    private TaskResponse createTask(TestUser user, UUID teamId, String title, String description, TaskPriority priority, Instant dueAt, UUID assigneeUserId) throws Exception {
        MvcResult result = createTaskRequest(user, teamId, title, description, priority, dueAt, assigneeUserId)
                .andExpect(status().isCreated()).andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), TaskResponse.class);
    }

    private ResultActions createTaskRequest(TestUser user, UUID teamId, String title, String description, TaskPriority priority, Instant dueAt, UUID assigneeUserId) throws Exception {
        return mockMvc.perform(post(tasksUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CreateTaskRequest(title, description, priority, dueAt, assigneeUserId))));
    }

    private ResultActions configure(TestUser user, UUID teamId, List<TaskStatus> statuses) throws Exception {
        return mockMvc.perform(put(kanbanUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(new ConfigureKanbanRequest(statuses))));
    }

    private ResultActions updateTask(TestUser user, UUID teamId, UUID taskId, String body) throws Exception {
        return mockMvc.perform(patch(taskUrl(teamId, taskId)).header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions assignTask(TestUser user, UUID teamId, UUID taskId, UUID assigneeUserId) throws Exception {
        return mockMvc.perform(patch(taskUrl(teamId, taskId) + "/assignee").header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content("{\"assigneeUserId\":\"" + assigneeUserId + "\"}"));
    }

    private ResultActions changeStatus(TestUser user, UUID teamId, UUID taskId, TaskStatus status) throws Exception {
        return mockMvc.perform(patch(taskUrl(teamId, taskId) + "/status").header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + status.name() + "\"}"));
    }

    private ResultActions approve(TestUser user, UUID teamId, UUID taskId) throws Exception {
        return mockMvc.perform(post(taskUrl(teamId, taskId) + "/approve").header(HttpHeaders.AUTHORIZATION, bearer(user)));
    }

    private String tasksUrl(UUID teamId) {
        return TEAMS_URL + "/" + teamId + "/tasks";
    }

    private String taskUrl(UUID teamId, UUID taskId) {
        return tasksUrl(teamId) + "/" + taskId;
    }

    private String kanbanUrl(UUID teamId) {
        return TEAMS_URL + "/" + teamId + "/kanban/statuses";
    }

    private String bearer(TestUser user) {
        return "Bearer " + user.accessToken();
    }

    private record TestUser(UUID id, String email, String accessToken) {}
}
