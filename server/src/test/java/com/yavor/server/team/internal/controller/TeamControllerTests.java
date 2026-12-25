package com.yavor.server.team.internal.controller;

import com.yavor.server.auth.internal.dto.request.LoginRequest;
import com.yavor.server.auth.internal.dto.request.RegisterRequest;
import com.yavor.server.auth.internal.dto.request.VerifyEmailRequest;
import com.yavor.server.auth.internal.entity.User;
import com.yavor.server.auth.internal.repository.UserRepository;
import com.yavor.server.auth.internal.service.AuthService;
import com.yavor.server.exception.custom.EmailDeliveryException;
import com.yavor.server.notification.api.NotificationApi;
import com.yavor.server.team.api.TeamApi;
import com.yavor.server.team.api.TeamMemberSummary;
import com.yavor.server.team.api.TeamRole;
import com.yavor.server.team.internal.dto.response.TeamInvitationResponse;
import com.yavor.server.team.internal.dto.response.TeamResponse;
import com.yavor.server.team.internal.entity.InvitationStatus;
import com.yavor.server.team.internal.entity.TeamInvitation;
import com.yavor.server.team.internal.repository.TeamInvitationRepository;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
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
class TeamControllerTests {

    private static final String TEAMS_URL = "/api/v1/teams";
    private static final String INVITATIONS_URL = "/api/v1/team-invitations";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private TeamInvitationRepository teamInvitationRepository;

    @Autowired
    private TeamApi teamApi;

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
    void createsTeamWithOwnerAndListsOnlyPersonalTeams() throws Exception {
        TestUser owner = createUser();
        TestUser outsider = createUser();
        UUID teamId = createTeam(owner);
        UUID otherTeamId = createTeam(outsider);

        assertThat(teamApi.findMemberRole(teamId, owner.id())).contains(TeamRole.OWNER);
        assertThat(teamApi.findTeamIdsByUser(owner.id())).containsExactly(teamId);
        assertThat(teamApi.findTeamById(teamId)).isPresent();
        assertThat(teamApi.findMembers(teamId)).extracting(TeamMemberSummary::userId).containsExactly(owner.id());

        mockMvc.perform(get(TEAMS_URL).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].teamId").value(teamId.toString()))
                .andExpect(jsonPath("$[0].role").value("OWNER"));

        mockMvc.perform(get(teamUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Test Team"));
        mockMvc.perform(get(teamUrl(otherTeamId)).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isForbidden());
    }

    @Test
    void updatesAndDeletesTeamOnlyAsOwner() throws Exception {
        TestUser owner = createUser();
        TestUser member = createUser();
        UUID teamId = createTeam(owner);
        acceptInvitation(invite(owner, teamId, member.email()), member).andExpect(status().isOk());

        mockMvc.perform(patch(teamUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  Updated Team  "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Team"))
                .andExpect(jsonPath("$.description").value("Test description"));

        mockMvc.perform(patch(teamUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(member))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Forbidden\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(teamUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch(teamUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"description\":\"\"}"))
                .andExpect(status().isOk());
        assertThat(teamRepository.findById(teamId).orElseThrow().getDescription()).isNull();

        mockMvc.perform(delete(teamUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());
        assertThat(teamApi.findTeamById(teamId)).isEmpty();
        assertThat(teamApi.isMember(teamId, member.id())).isFalse();
        assertThat(teamInvitationRepository.findAllByTeamId(teamId)).isEmpty();
    }

    @Test
    void enforcesMemberAndManagerPermissionsAndSupportsMultipleManagers() throws Exception {
        TestUser owner = createUser();
        TestUser firstMember = createUser();
        TestUser secondMember = createUser();
        UUID teamId = createTeam(owner);
        acceptInvitation(invite(owner, teamId, firstMember.email()), firstMember).andExpect(status().isOk());
        acceptInvitation(invite(owner, teamId, secondMember.email()), secondMember).andExpect(status().isOk());

        updateRole(owner, teamId, firstMember.id(), "MANAGER").andExpect(status().isOk());
        updateRole(owner, teamId, secondMember.id(), "MANAGER").andExpect(status().isOk());
        assertThat(teamApi.findMemberRole(teamId, firstMember.id())).contains(TeamRole.MANAGER);
        assertThat(teamApi.findMemberRole(teamId, secondMember.id())).contains(TeamRole.MANAGER);

        updateRole(owner, teamId, secondMember.id(), "MEMBER").andExpect(status().isOk());
        updateRole(owner, teamId, secondMember.id(), "OWNER").andExpect(status().isBadRequest());
        updateRole(owner, teamId, owner.id(), "MEMBER").andExpect(status().isForbidden());
        updateRole(firstMember, teamId, secondMember.id(), "MANAGER").andExpect(status().isForbidden());
        updateRole(secondMember, teamId, firstMember.id(), "MEMBER").andExpect(status().isForbidden());

        mockMvc.perform(get(teamUrl(teamId) + "/members").header(HttpHeaders.AUTHORIZATION, bearer(firstMember)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        mockMvc.perform(get(teamUrl(teamId) + "/members").header(HttpHeaders.AUTHORIZATION, bearer(secondMember)))
                .andExpect(status().isOk());
        mockMvc.perform(patch(teamUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(firstMember))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Forbidden\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(teamUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(firstMember)))
                .andExpect(status().isForbidden());
        inviteRequest(firstMember, teamId, "unknown@example.com").andExpect(status().isForbidden());
        inviteRequest(secondMember, teamId, "unknown@example.com").andExpect(status().isForbidden());
        mockMvc.perform(get(teamUrl(teamId) + "/invitations").header(HttpHeaders.AUTHORIZATION, bearer(firstMember)))
                .andExpect(status().isForbidden());

        removeMember(firstMember, teamId, secondMember.id()).andExpect(status().isForbidden());
        removeMember(owner, teamId, owner.id()).andExpect(status().isForbidden());
        leaveTeam(owner, teamId).andExpect(status().isForbidden());

        leaveTeam(firstMember, teamId).andExpect(status().isNoContent());
        assertThat(teamApi.isMember(teamId, firstMember.id())).isFalse();
        removeMember(owner, teamId, secondMember.id()).andExpect(status().isNoContent());
        assertThat(teamApi.isMember(teamId, secondMember.id())).isFalse();
        assertThat(teamApi.findMembers(teamId)).hasSize(1);
    }

    @Test
    void allowsMemberToLeaveAndOwnerToRemoveManager() throws Exception {
        TestUser owner = createUser();
        TestUser manager = createUser();
        TestUser member = createUser();
        UUID teamId = createTeam(owner);
        acceptInvitation(invite(owner, teamId, manager.email()), manager).andExpect(status().isOk());
        acceptInvitation(invite(owner, teamId, member.email()), member).andExpect(status().isOk());
        updateRole(owner, teamId, manager.id(), "MANAGER").andExpect(status().isOk());

        leaveTeam(member, teamId).andExpect(status().isNoContent());
        removeMember(owner, teamId, manager.id()).andExpect(status().isNoContent());
        assertThat(teamApi.findMembers(teamId)).extracting(TeamMemberSummary::userId).containsExactly(owner.id());
    }

    @Test
    void limitsMemberProfilesAndAvatarsToUsersInTheSameTeam() throws Exception {
        TestUser owner = createUser();
        TestUser member = createUser();
        TestUser outsider = createUser();
        UUID teamId = createTeam(owner);
        acceptInvitation(invite(owner, teamId, member.email()), member).andExpect(status().isOk());
        String ownerProfilePath = teamUrl(teamId) + "/members/" + owner.id();

        mockMvc.perform(get(ownerProfilePath + "/profile").header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(owner.id().toString()))
                .andExpect(jsonPath("$.firstName").value("Test"))
                .andExpect(jsonPath("$.role").value("OWNER"));
        mockMvc.perform(get(ownerProfilePath + "/avatar").header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/svg+xml"));
        mockMvc.perform(get(ownerProfilePath + "/profile").header(HttpHeaders.AUTHORIZATION, bearer(outsider)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(ownerProfilePath + "/avatar").header(HttpHeaders.AUTHORIZATION, bearer(outsider)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(teamUrl(teamId) + "/members/" + outsider.id() + "/profile")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNotFound());

        leaveTeam(member, teamId).andExpect(status().isNoContent());
        mockMvc.perform(get(ownerProfilePath + "/profile").header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isForbidden());
    }

    @Test
    void invitesRegisteredUserAndResolvesInvitationOnlyForRecipient() throws Exception {
        TestUser owner = createUser();
        TestUser recipient = createUser();
        TestUser outsider = createUser();
        UUID teamId = createTeam(owner);
        UUID invitationId = invite(owner, teamId, recipient.email().toUpperCase(Locale.ROOT));

        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(notificationApi).sendTeamInvitationEmail(eq(recipient.email()), eq("Test Team"), eq("Test User"), linkCaptor.capture(), eq(7L));
        String invitationLink = linkCaptor.getValue();
        assertThat(invitationLink).startsWith("http://localhost:5173/invitations?token=");
        String token = invitationLink.substring(invitationLink.indexOf("token=") + 6);
        assertThat(token).matches("[A-Za-z0-9_-]{43}");

        TeamInvitation invitation = teamInvitationRepository.findById(invitationId).orElseThrow();
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        assertThat(invitation.getTokenHash()).isEqualTo(hash).isNotEqualTo(token);

        mockMvc.perform(get(INVITATIONS_URL).header(HttpHeaders.AUTHORIZATION, bearer(recipient)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].invitationId").value(invitationId.toString()))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].tokenHash").doesNotExist());
        mockMvc.perform(get(INVITATIONS_URL).header(HttpHeaders.AUTHORIZATION, bearer(outsider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get(teamUrl(teamId) + "/invitations").header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].status").value("PENDING"));

        resolveInvitation(recipient, "A".repeat(43)).andExpect(status().isNotFound());
        resolveInvitation(outsider, token).andExpect(status().isForbidden());
        resolveInvitation(recipient, token).andExpect(status().isOk())
                .andExpect(jsonPath("$.invitationId").value(invitationId.toString()));
        acceptInvitation(invitationId, outsider).andExpect(status().isForbidden());
        acceptInvitation(invitationId, recipient).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        assertThat(teamApi.findMemberRole(teamId, recipient.id())).contains(TeamRole.MEMBER);
        assertThat(teamInvitationRepository.findById(invitationId).orElseThrow().getRespondedAt()).isNotNull();
        acceptInvitation(invitationId, recipient).andExpect(status().isConflict());
        resolveInvitation(recipient, token).andExpect(status().isConflict());
        inviteRequest(owner, teamId, recipient.email()).andExpect(status().isConflict());
    }

    @Test
    void rejectsUnknownUnverifiedInactiveAndDuplicateInvitees() throws Exception {
        TestUser owner = createUser();
        TestUser recipient = createUser();
        String unverifiedEmail = registerUser();
        TestUser inactive = createUser();
        User inactiveUser = userRepository.findById(inactive.id()).orElseThrow();
        inactiveUser.setActive(false);
        userRepository.save(inactiveUser);
        UUID teamId = createTeam(owner);

        inviteRequest(owner, teamId, "missing-" + UUID.randomUUID() + "@example.com").andExpect(status().isNotFound());
        inviteRequest(owner, teamId, unverifiedEmail).andExpect(status().isNotFound());
        inviteRequest(owner, teamId, inactive.email()).andExpect(status().isNotFound());
        inviteRequest(owner, teamId, owner.email()).andExpect(status().isConflict());
        invite(owner, teamId, recipient.email());
        inviteRequest(owner, teamId, recipient.email().toUpperCase(Locale.ROOT)).andExpect(status().isConflict());
        assertThat(teamInvitationRepository.findAllByTeamId(teamId)).hasSize(1);
    }

    @Test
    void rejectsCancelsAndAllowsNewInvitations() throws Exception {
        TestUser owner = createUser();
        TestUser recipient = createUser();
        UUID teamId = createTeam(owner);
        UUID rejectedId = invite(owner, teamId, recipient.email());

        mockMvc.perform(post(INVITATIONS_URL + "/" + rejectedId + "/reject")
                        .header(HttpHeaders.AUTHORIZATION, bearer(recipient)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"));
        acceptInvitation(rejectedId, recipient).andExpect(status().isConflict());
        assertThat(teamApi.isMember(teamId, recipient.id())).isFalse();

        UUID canceledId = invite(owner, teamId, recipient.email());
        mockMvc.perform(delete(teamUrl(teamId) + "/invitations/" + canceledId).header(HttpHeaders.AUTHORIZATION, bearer(recipient)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(teamUrl(teamId) + "/invitations/" + canceledId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());
        assertThat(teamInvitationRepository.findById(canceledId).orElseThrow().getStatus()).isEqualTo(InvitationStatus.CANCELED);
        acceptInvitation(canceledId, recipient).andExpect(status().isConflict());

        acceptInvitation(invite(owner, teamId, recipient.email()), recipient).andExpect(status().isOk());
        assertThat(teamApi.isMember(teamId, recipient.id())).isTrue();
    }

    @Test
    void preservesInvitationWhenEmailDeliveryFails() throws Exception {
        TestUser owner = createUser();
        TestUser recipient = createUser();
        UUID teamId = createTeam(owner);
        doThrow(new EmailDeliveryException("Unable to send email", new IllegalStateException("SMTP unavailable")))
                .when(notificationApi).sendTeamInvitationEmail(eq(recipient.email()), anyString(), anyString(), anyString(), eq(7L));

        inviteRequest(owner, teamId, recipient.email()).andExpect(status().isServiceUnavailable());

        List<TeamInvitation> invitations = teamInvitationRepository.findAllByTeamId(teamId);
        assertThat(invitations).hasSize(1);
        TeamInvitation invitation = invitations.getFirst();
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.PENDING);
        acceptInvitation(invitation.getId(), recipient).andExpect(status().isOk());
        assertThat(teamApi.isMember(teamId, recipient.id())).isTrue();
    }

    @Test
    void expiresInvitationsAndAllowsReplacement() throws Exception {
        TestUser owner = createUser();
        TestUser recipient = createUser();
        UUID teamId = createTeam(owner);
        UUID expiredId = invite(owner, teamId, recipient.email());
        expireInvitation(expiredId);

        mockMvc.perform(get(INVITATIONS_URL).header(HttpHeaders.AUTHORIZATION, bearer(recipient)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].status").value("EXPIRED"));
        acceptInvitation(expiredId, recipient).andExpect(status().isGone());
        assertThat(teamInvitationRepository.findById(expiredId).orElseThrow().getStatus()).isEqualTo(InvitationStatus.EXPIRED);

        UUID secondId = invite(owner, teamId, recipient.email());
        expireInvitation(secondId);
        UUID replacementId = invite(owner, teamId, recipient.email());
        assertThat(teamInvitationRepository.findById(secondId).orElseThrow().getStatus()).isEqualTo(InvitationStatus.EXPIRED);
        assertThat(replacementId).isNotEqualTo(secondId);
        acceptInvitation(replacementId, recipient).andExpect(status().isOk());
    }

    @Test
    void acceptsInvitationOnlyOnceDuringConcurrentRequests() throws Exception {
        TestUser owner = createUser();
        TestUser recipient = createUser();
        UUID teamId = createTeam(owner);
        UUID invitationId = invite(owner, teamId, recipient.email());
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Integer> first = executor.submit(() -> {
                start.await();
                return acceptInvitation(invitationId, recipient).andReturn().getResponse().getStatus();
            });
            Future<Integer> second = executor.submit(() -> {
                start.await();
                return acceptInvitation(invitationId, recipient).andReturn().getResponse().getStatus();
            });
            start.countDown();

            assertThat(List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(200, 409);
        }

        assertThat(teamApi.findMembers(teamId)).extracting(TeamMemberSummary::userId)
                .containsExactlyInAnyOrder(owner.id(), recipient.id());
    }

    @Test
    void requiresAuthenticationAndValidTeamData() throws Exception {
        mockMvc.perform(get(TEAMS_URL)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(INVITATIONS_URL)).andExpect(status().isUnauthorized());
        TestUser user = createUser();
        mockMvc.perform(post(TEAMS_URL).header(HttpHeaders.AUTHORIZATION, bearer(user))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest());
        assertThat(teamApi.findTeamIdsByUser(user.id())).isEmpty();
    }

    private String registerUser() {
        String email = "team-test-" + UUID.randomUUID() + "@example.com";
        authService.registerUser(new RegisterRequest("Test", "User", email, "Password123"));
        createdUsers.add(userRepository.findByEmail(email).orElseThrow().getId());

        return email;
    }

    private TestUser createUser() {
        String email = registerUser();
        UUID userId = userRepository.findByEmail(email).orElseThrow().getId();
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(notificationApi).sendVerificationEmail(eq(email), captor.capture(), eq(10L));
        authService.verifyEmail(new VerifyEmailRequest(email, captor.getValue()));

        String accessToken = authService.loginUser(new LoginRequest(email, "Password123")).response().accessToken();
        return new TestUser(userId, email, accessToken);
    }

    private UUID createTeam(TestUser owner) throws Exception {
        MvcResult result = mockMvc.perform(post(TEAMS_URL).header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  Test Team  ","description":"Test description"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("OWNER"))
                .andReturn();
        UUID teamId = objectMapper.readValue(result.getResponse().getContentAsString(), TeamResponse.class).teamId();
        createdTeams.add(teamId);
        return teamId;
    }

    private UUID invite(TestUser owner, UUID teamId, String email) throws Exception {
        MvcResult result = inviteRequest(owner, teamId, email).andExpect(status().isCreated()).andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), TeamInvitationResponse.class).invitationId();
    }

    private ResultActions inviteRequest(TestUser user, UUID teamId, String email) throws Exception {
        return mockMvc.perform(post(teamUrl(teamId) + "/invitations").header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s"}
                        """.formatted(email)));
    }

    private ResultActions resolveInvitation(TestUser user, String token) throws Exception {
        return mockMvc.perform(post(INVITATIONS_URL + "/resolve").header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"token":"%s"}
                        """.formatted(token)));
    }

    private ResultActions acceptInvitation(UUID invitationId, TestUser recipient) throws Exception {
        return mockMvc.perform(post(INVITATIONS_URL + "/" + invitationId + "/accept")
                .header(HttpHeaders.AUTHORIZATION, bearer(recipient)));
    }

    private ResultActions updateRole(TestUser user, UUID teamId, UUID targetUserId, String role) throws Exception {
        return mockMvc.perform(patch(teamUrl(teamId) + "/members/" + targetUserId + "/role")
                .header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"role":"%s"}
                        """.formatted(role)));
    }

    private ResultActions removeMember(TestUser user, UUID teamId, UUID targetUserId) throws Exception {
        return mockMvc.perform(delete(teamUrl(teamId) + "/members/" + targetUserId)
                .header(HttpHeaders.AUTHORIZATION, bearer(user)));
    }

    private ResultActions leaveTeam(TestUser user, UUID teamId) throws Exception {
        return mockMvc.perform(post(teamUrl(teamId) + "/leave").header(HttpHeaders.AUTHORIZATION, bearer(user)));
    }

    private void expireInvitation(UUID invitationId) {
        TeamInvitation invitation = teamInvitationRepository.findById(invitationId).orElseThrow();
        invitation.setExpiresAt(Instant.now().minusSeconds(1));
        teamInvitationRepository.save(invitation);
    }

    private String teamUrl(UUID teamId) {
        return TEAMS_URL + "/" + teamId;
    }

    private String bearer(TestUser user) {
        return "Bearer " + user.accessToken();
    }

    private record TestUser(UUID id, String email, String accessToken) {}
}
