package com.yavor.server.chat.internal.controller;

import com.yavor.server.auth.internal.dto.request.LoginRequest;
import com.yavor.server.auth.internal.dto.request.RegisterRequest;
import com.yavor.server.auth.internal.dto.request.VerifyEmailRequest;
import com.yavor.server.auth.internal.repository.UserRepository;
import com.yavor.server.auth.internal.service.AuthService;
import com.yavor.server.auth.internal.service.RefreshSessionService;
import com.yavor.server.chat.internal.dto.request.ChatMessageRequest;
import com.yavor.server.chat.internal.dto.response.ChatErrorResponse;
import com.yavor.server.chat.internal.dto.response.ChatMessageEvent;
import com.yavor.server.chat.internal.dto.response.ChatMessageEventType;
import com.yavor.server.chat.internal.dto.response.ChatMessageResponse;
import com.yavor.server.chat.internal.entity.ChatMessage;
import com.yavor.server.chat.internal.repository.ChatMessageRepository;
import com.yavor.server.notification.api.NotificationApi;
import com.yavor.server.team.internal.dto.response.TeamInvitationResponse;
import com.yavor.server.team.internal.dto.response.TeamResponse;
import com.yavor.server.team.internal.repository.TeamRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ChatControllerTests {

    private static final String TEAMS_URL = "/api/v1/teams";

    @LocalServerPort
    private int port;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AuthService authService;

    @Autowired
    private RefreshSessionService refreshSessionService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SimpUserRegistry simpUserRegistry;

    @MockitoBean
    private NotificationApi notificationApi;

    private MockMvc mockMvc;
    private final List<UUID> createdUsers = new ArrayList<>();
    private final List<UUID> createdTeams = new ArrayList<>();
    private final List<WebSocket> sockets = new ArrayList<>();
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    @AfterEach
    void cleanUp() {
        sockets.forEach(WebSocket::abort);
        httpClient.close();
        createdTeams.forEach(teamRepository::deleteById);
        createdUsers.forEach(userRepository::deleteById);
    }

    @Test
    void allowsTeamMembersToSendReadAndEditOnlyOwnMessages() throws Exception {
        TestUser owner = createUser();
        TestUser member = createUser();
        TestUser outsider = createUser();
        UUID teamId = createTeam(owner);
        inviteMember(owner, teamId, member);

        ChatMessageResponse ownerMessage = sendMessage(owner, teamId, "Owner message");
        ChatMessageResponse memberMessage = sendMessage(member, teamId, "Member message");

        mockMvc.perform(get(chatUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.messages[0].senderName").value("Test User"))
                .andExpect(jsonPath("$.messages[0].senderUserId").value(owner.id().toString()));
        mockMvc.perform(get(chatUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(outsider)))
                .andExpect(status().isForbidden());
        sendMessageRequest(outsider, teamId, "Forbidden").andExpect(status().isForbidden());

        editMessage(owner, teamId, memberMessage.messageId(), "Forbidden edit").andExpect(status().isForbidden());
        deleteMessage(owner, teamId, memberMessage.messageId()).andExpect(status().isForbidden());
        editMessage(member, teamId, ownerMessage.messageId(), "Forbidden edit").andExpect(status().isForbidden());

        editMessage(member, teamId, memberMessage.messageId(), "Updated message")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Updated message"))
                .andExpect(jsonPath("$.editedAt").isNotEmpty());
        deleteMessage(member, teamId, memberMessage.messageId()).andExpect(status().isNoContent());
        ChatMessage deleted = chatMessageRepository.findById(memberMessage.messageId()).orElseThrow();
        assertThat(deleted.getContent()).isNull();
        assertThat(deleted.getDeletedAt()).isNotNull();
        editMessage(member, teamId, memberMessage.messageId(), "Cannot restore").andExpect(status().isBadRequest());

        mockMvc.perform(get(chatUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[1].deletedAt").isNotEmpty());
    }

    @Test
    void pagesChatHistoryAndKeepsMessagesWithinTheirTeam() throws Exception {
        TestUser owner = createUser();
        UUID teamId = createTeam(owner);
        UUID secondTeamId = createTeam(owner);
        ChatMessageResponse first = sendMessage(owner, teamId, "First message");
        ChatMessageResponse second = sendMessage(owner, teamId, "Second message");
        ChatMessageResponse third = sendMessage(owner, teamId, "Third message");
        sendMessage(owner, secondTeamId, "Other team message");

        mockMvc.perform(get(chatUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(owner)).param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0].messageId").value(second.messageId().toString()))
                .andExpect(jsonPath("$.messages[1].messageId").value(third.messageId().toString()))
                .andExpect(jsonPath("$.hasMore").value(true))
                .andExpect(jsonPath("$.nextBefore").value(second.messageId().toString()));

        mockMvc.perform(get(chatUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .param("before", second.messageId().toString()).param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(1))
                .andExpect(jsonPath("$.messages[0].messageId").value(first.messageId().toString()))
                .andExpect(jsonPath("$.hasMore").value(false));

        mockMvc.perform(get(chatUrl(secondTeamId)).header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .param("before", second.messageId().toString()))
                .andExpect(status().isNotFound());
        editMessage(owner, secondTeamId, third.messageId(), "Wrong team").andExpect(status().isNotFound());
        mockMvc.perform(delete(TEAMS_URL + "/" + teamId).header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());
        assertThat(chatMessageRepository.findById(first.messageId())).isEmpty();
    }

    @Test
    void rejectsInvalidContentAndUnauthenticatedChatRequests() throws Exception {
        TestUser owner = createUser();
        UUID teamId = createTeam(owner);
        mockMvc.perform(get(chatUrl(teamId))).andExpect(status().isUnauthorized());
        sendMessageRequest(owner, teamId, "   ").andExpect(status().isBadRequest());
        sendMessageRequest(owner, teamId, "a".repeat(4001)).andExpect(status().isBadRequest());
        mockMvc.perform(get(chatUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(owner)).param("limit", "101"))
                .andExpect(status().isBadRequest());
        assertThat(chatMessageRepository.findLatestMessages(teamId, PageRequest.of(0, 10))).isEmpty();
    }

    @Test
    void invitationChangesReachOnlyRecipientAndInviter() throws Exception {
        TestUser owner = createUser();
        TestUser recipient = createUser();
        TestUser outsider = createUser();
        UUID teamId = createTeam(owner);
        StompConnection ownerSocket = connect(owner.accessToken());
        StompConnection recipientSocket = connect(recipient.accessToken());
        StompConnection outsiderSocket = connect(outsider.accessToken());
        subscribeDestination(ownerSocket, owner, "/user/queue/invitations");
        subscribeDestination(recipientSocket, recipient, "/user/queue/invitations");
        subscribeDestination(outsiderSocket, outsider, "/user/queue/invitations");
        MvcResult result = mockMvc.perform(post(TEAMS_URL + "/" + teamId + "/invitations")
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("email", recipient.email()))))
                .andExpect(status().isCreated()).andReturn();
        UUID invitationId = objectMapper.readValue(result.getResponse().getContentAsString(), TeamInvitationResponse.class).invitationId();
        assertThat(awaitFrame(recipientSocket)).startsWith("MESSAGE\n").contains("INVITATIONS_CHANGED");
        assertThat(awaitFrame(ownerSocket)).startsWith("MESSAGE\n").contains("INVITATIONS_CHANGED");
        assertNoMessage(outsiderSocket);
        mockMvc.perform(delete(TEAMS_URL + "/" + teamId + "/invitations/" + invitationId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(owner)))
                .andExpect(status().isNoContent());
        assertThat(awaitFrame(recipientSocket)).startsWith("MESSAGE\n").contains("INVITATIONS_CHANGED");
        assertThat(awaitFrame(ownerSocket)).startsWith("MESSAGE\n").contains("INVITATIONS_CHANGED");
        assertNoMessage(outsiderSocket);
        sendFrame(outsiderSocket, "SEND\ndestination:/user/queue/invitations\n\n{}\0");
        expectStompError(outsiderSocket);
    }

    @Test
    void broadcastsWebSocketMessagesAndRestEditsAndDeletionsInRealTime() throws Exception {
        TestUser owner = createUser();
        TestUser member = createUser();
        UUID teamId = createTeam(owner);
        inviteMember(owner, teamId, member);
        StompConnection ownerSocket = connect(owner.accessToken());
        StompConnection memberSocket = connect(member.accessToken());
        subscribe(ownerSocket, owner, teamId);
        subscribe(memberSocket, member, teamId);

        sendStompMessage(memberSocket, teamId, "Live message");
        ChatMessageEvent ownerEvent = receiveMessage(ownerSocket);
        ChatMessageEvent memberEvent = receiveMessage(memberSocket);
        assertThat(ownerEvent.type()).isEqualTo(ChatMessageEventType.CREATED);
        assertThat(ownerEvent.message().content()).isEqualTo("Live message");
        assertThat(ownerEvent.message().senderUserId()).isEqualTo(member.id());
        assertThat(memberEvent.message().messageId()).isEqualTo(ownerEvent.message().messageId());

        UUID messageId = ownerEvent.message().messageId();
        assertThat(chatMessageRepository.findById(messageId)).isPresent();
        editMessage(member, teamId, messageId, "Live edit").andExpect(status().isOk());
        ChatMessageEvent updated = receiveMessage(ownerSocket);
        assertThat(updated.type()).isEqualTo(ChatMessageEventType.UPDATED);
        assertThat(updated.message().content()).isEqualTo("Live edit");
        deleteMessage(member, teamId, messageId).andExpect(status().isNoContent());
        ChatMessageEvent deleted = receiveMessage(ownerSocket);
        assertThat(deleted.type()).isEqualTo(ChatMessageEventType.DELETED);
        assertThat(deleted.message().content()).isNull();
        assertThat(deleted.message().deletedAt()).isNotNull();
    }

    @Test
    void rejectsInvalidWebSocketAuthenticationAndUnauthorizedDestinations() throws Exception {
        TestUser owner = createUser();
        TestUser outsider = createUser();
        UUID teamId = createTeam(owner);

        StompConnection invalid = openSocket();
        sendConnect(invalid, "invalid-token");
        expectStompError(invalid);

        StompConnection outsideSocket = connect(outsider.accessToken());
        sendSubscribe(outsideSocket, teamId);
        expectStompError(outsideSocket);

        StompConnection ownerSocket = connect(owner.accessToken());
        sendFrame(ownerSocket, "SEND\ndestination:" + topic(teamId) + "\ncontent-type:application/json\n\n{\"content\":\"direct broker send\"}\0");
        expectStompError(ownerSocket);
        assertThat(chatMessageRepository.findLatestMessages(teamId, PageRequest.of(0, 10))).isEmpty();
    }

    @Test
    void reportsInvalidChatMessageOnlyToItsSender() throws Exception {
        TestUser owner = createUser();
        TestUser member = createUser();
        UUID teamId = createTeam(owner);
        inviteMember(owner, teamId, member);
        StompConnection ownerSocket = connect(owner.accessToken());
        StompConnection memberSocket = connect(member.accessToken());
        subscribe(ownerSocket, owner, teamId);
        subscribeDestination(memberSocket, member, "/user/queue/chat-errors");

        sendStompMessage(memberSocket, teamId, "   ");
        String frame = awaitFrame(memberSocket);
        assertThat(frame).startsWith("MESSAGE\n");
        int bodyStart = frame.indexOf("\n\n") + 2;
        int bodyEnd = frame.indexOf('\0', bodyStart);
        ChatErrorResponse error = objectMapper.readValue(frame.substring(bodyStart, bodyEnd), ChatErrorResponse.class);
        assertThat(error.status()).isEqualTo(400);
        assertNoMessage(ownerSocket);
        assertThat(chatMessageRepository.findLatestMessages(teamId, PageRequest.of(0, 10))).isEmpty();

        sendStompMessage(memberSocket, teamId, "Valid message");
        assertThat(receiveMessage(ownerSocket).message().content()).isEqualTo("Valid message");
    }

    @Test
    void stopsMessageDeliveryWhenMemberLeavesAndWhenSessionIsRevoked() throws Exception {
        TestUser owner = createUser();
        TestUser member = createUser();
        TestUser otherMember = createUser();
        UUID teamId = createTeam(owner);
        inviteMember(owner, teamId, member);
        inviteMember(owner, teamId, otherMember);
        StompConnection memberSocket = connect(member.accessToken());
        StompConnection otherSocket = connect(otherMember.accessToken());
        subscribe(memberSocket, member, teamId);
        subscribe(otherSocket, otherMember, teamId);

        sendMessage(owner, teamId, "Before removal");
        assertThat(receiveMessage(memberSocket).message().content()).isEqualTo("Before removal");
        assertThat(receiveMessage(otherSocket).message().content()).isEqualTo("Before removal");
        mockMvc.perform(post(TEAMS_URL + "/" + teamId + "/leave").header(HttpHeaders.AUTHORIZATION, bearer(member)))
                .andExpect(status().isNoContent());
        refreshSessionService.logout(otherMember.refreshToken());

        sendMessage(owner, teamId, "After removal and logout");
        assertNoMessage(memberSocket);
        assertNoMessage(otherSocket);

        sendStompMessage(memberSocket, teamId, "Forbidden after leaving");
        expectStompError(memberSocket);
        sendStompMessage(otherSocket, teamId, "Forbidden after logout");
        expectStompError(otherSocket);
    }

    private TestUser createUser() {
        String email = "chat-test-" + UUID.randomUUID() + "@example.com";
        authService.registerUser(new RegisterRequest("Test", "User", email, "Password123"));
        UUID userId = userRepository.findByEmail(email).orElseThrow().getId();
        createdUsers.add(userId);
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(notificationApi).sendVerificationEmail(eq(email), captor.capture(), eq(10L));
        authService.verifyEmail(new VerifyEmailRequest(email, captor.getValue()));

        RefreshSessionService.SessionTokens tokens = authService.loginUser(new LoginRequest(email, "Password123"));
        return new TestUser(userId, email, tokens.response().accessToken(), tokens.refreshToken());
    }

    private UUID createTeam(TestUser owner) throws Exception {
        MvcResult result = mockMvc.perform(post(TEAMS_URL).header(HttpHeaders.AUTHORIZATION, bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Chat Team\"}"))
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

    private ChatMessageResponse sendMessage(TestUser user, UUID teamId, String content) throws Exception {
        MvcResult result = sendMessageRequest(user, teamId, content).andExpect(status().isCreated()).andReturn();
        return objectMapper.readValue(result.getResponse().getContentAsString(), ChatMessageResponse.class);
    }

    private ResultActions sendMessageRequest(TestUser user, UUID teamId, String content) throws Exception {
        return mockMvc.perform(post(chatUrl(teamId)).header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(new ChatMessageRequest(content))));
    }

    private ResultActions editMessage(TestUser user, UUID teamId, UUID messageId, String content) throws Exception {
        return mockMvc.perform(patch(chatUrl(teamId) + "/" + messageId).header(HttpHeaders.AUTHORIZATION, bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(new ChatMessageRequest(content))));
    }

    private ResultActions deleteMessage(TestUser user, UUID teamId, UUID messageId) throws Exception {
        return mockMvc.perform(delete(chatUrl(teamId) + "/" + messageId).header(HttpHeaders.AUTHORIZATION, bearer(user)));
    }

    private StompConnection openSocket() throws Exception {
        BlockingQueue<String> frames = new LinkedBlockingQueue<>();
        WebSocket socket = httpClient.newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .subprotocols("v12.stomp")
                .buildAsync(URI.create("ws://localhost:" + port + "/ws"), new StompListener(frames))
                .get(5, TimeUnit.SECONDS);
        sockets.add(socket);
        return new StompConnection(socket, frames);
    }

    private StompConnection connect(String token) throws Exception {
        StompConnection connection = openSocket();
        sendConnect(connection, token);
        assertThat(awaitFrame(connection)).startsWith("CONNECTED\n");
        return connection;
    }

    private void sendConnect(StompConnection connection, String token) throws Exception {
        sendFrame(connection, "CONNECT\naccept-version:1.2\nhost:localhost\nAuthorization:Bearer " + token + "\nheart-beat:0,0\n\n\0");
    }

    private void subscribe(StompConnection connection, TestUser user, UUID teamId) throws Exception {
        subscribeDestination(connection, user, topic(teamId));
    }

    private void subscribeDestination(StompConnection connection, TestUser user, String destination) throws Exception {
        sendFrame(connection, "SUBSCRIBE\nid:chat-1\ndestination:" + destination + "\nack:auto\n\n\0");
        long timeout = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);

        while (System.nanoTime() < timeout) {
            SimpUser connectedUser = simpUserRegistry.getUser(user.id().toString());

            if (connectedUser != null && connectedUser.getSessions().stream().flatMap(session -> session.getSubscriptions().stream())
                    .anyMatch(subscription -> destination.equals(subscription.getDestination()))) {
                return;
            }

            Thread.sleep(20);
        }

        throw new AssertionError("STOMP subscription was not registered");
    }

    private void sendSubscribe(StompConnection connection, UUID teamId) throws Exception {
        sendFrame(connection, "SUBSCRIBE\nid:chat-1\ndestination:" + topic(teamId) + "\nack:auto\n\n\0");
    }

    private void sendStompMessage(StompConnection connection, UUID teamId, String content) throws Exception {
        String body = objectMapper.writeValueAsString(new ChatMessageRequest(content));
        String destination = "/app/teams/" + teamId + "/chat/messages";
        sendFrame(connection, "SEND\ndestination:" + destination + "\ncontent-type:application/json\ncontent-length:"
                + body.getBytes(StandardCharsets.UTF_8).length + "\n\n" + body + "\0");
    }

    private ChatMessageEvent receiveMessage(StompConnection connection) throws Exception {
        String frame = awaitFrame(connection);
        assertThat(frame).startsWith("MESSAGE\n");
        int bodyStart = frame.indexOf("\n\n") + 2;
        int bodyEnd = frame.indexOf('\0', bodyStart);
        return objectMapper.readValue(frame.substring(bodyStart, bodyEnd), ChatMessageEvent.class);
    }

    private void expectStompError(StompConnection connection) throws Exception {
        String frame = awaitFrame(connection);
        assertThat(frame).startsWith("ERROR\n");
    }

    private void assertNoMessage(StompConnection connection) throws Exception {
        String frame = connection.frames().poll(1, TimeUnit.SECONDS);
        assertThat(frame).isNull();
    }

    private String awaitFrame(StompConnection connection) throws InterruptedException {
        String frame = connection.frames().poll(5, TimeUnit.SECONDS);
        assertThat(frame).as("STOMP frame").isNotNull();
        return frame;
    }

    private void sendFrame(StompConnection connection, String frame) throws Exception {
        connection.socket().sendText(frame, true).get(5, TimeUnit.SECONDS);
    }

    private String topic(UUID teamId) {
        return "/topic/teams/" + teamId + "/chat";
    }

    private String chatUrl(UUID teamId) {
        return TEAMS_URL + "/" + teamId + "/chat/messages";
    }

    private String bearer(TestUser user) {
        return "Bearer " + user.accessToken();
    }

    private record TestUser(UUID id, String email, String accessToken, String refreshToken) {}

    private record StompConnection(WebSocket socket, BlockingQueue<String> frames) {}

    private static class StompListener implements WebSocket.Listener {

        private final BlockingQueue<String> frames;
        private final StringBuilder buffer = new StringBuilder();

        private StompListener(BlockingQueue<String> frames) {
            this.frames = frames;
        }

        @Override
        public void onOpen(WebSocket webSocket) {
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            buffer.append(data);

            if (last) {
                frames.add(buffer.toString());
                buffer.setLength(0);
            }

            webSocket.request(1);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            frames.add("CLOSED");
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            frames.add("TRANSPORT_ERROR");
        }
    }
}
