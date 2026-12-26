package com.yavor.server.chat.internal.websocket;

import com.yavor.server.auth.api.AccessTokenApi;
import com.yavor.server.auth.api.AccessTokenIdentity;
import com.yavor.server.team.api.TeamApi;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ChatInboundInterceptor implements ChannelInterceptor {

    private final AccessTokenApi accessTokenApi;
    private final TeamApi teamApi;
    private final ChatSocketSessions socketSessions;
    private final ObjectProvider<MessageChannel> outboundChannel;

    public ChatInboundInterceptor(AccessTokenApi accessTokenApi, TeamApi teamApi, ChatSocketSessions socketSessions, @Qualifier("clientOutboundChannel") ObjectProvider<MessageChannel> outboundChannel) {
        this.accessTokenApi = accessTokenApi;
        this.teamApi = teamApi;
        this.socketSessions = socketSessions;
        this.outboundChannel = outboundChannel;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        try {
            authorize(accessor);
            return message;
        } catch (MessageDeliveryException exception) {
            sendError(accessor.getSessionId(), exception.getMessage());
            return null;
        }
    }

    private void authorize(StompHeaderAccessor accessor) {
        StompCommand command = accessor.getCommand();

        if (command == StompCommand.CONNECT || command == StompCommand.STOMP) {
            authenticate(accessor);
            return;
        }

        if (command == StompCommand.DISCONNECT || command == StompCommand.UNSUBSCRIBE) {
            return;
        }

        AccessTokenIdentity identity = socketSessions.find(accessor.getSessionId());

        if (identity == null || !accessTokenApi.isActive(identity)) {
            throw new MessageDeliveryException("Authentication required");
        }

        String destination = accessor.getDestination();

        if (command == StompCommand.SUBSCRIBE) {
            if (!ChatDestinations.ERROR_SUBSCRIPTION.equals(destination)
                    && !ChatDestinations.INVITATION_SUBSCRIPTION.equals(destination)) {
                requireTeamMember(ChatDestinations.topicTeamId(destination), identity.userId());
            }
        } else if (command == StompCommand.SEND) {
            requireTeamMember(ChatDestinations.sendTeamId(destination), identity.userId());
        } else {
            throw new MessageDeliveryException("Unsupported STOMP command");
        }
    }

    private void sendError(String sessionId, String message) {
        if (sessionId == null) {
            return;
        }

        // Ordered inbound channels handle exceptions internally, so send the STOMP error explicitly.
        StompHeaderAccessor error = StompHeaderAccessor.create(StompCommand.ERROR);
        error.setSessionId(sessionId);
        error.setMessage(message);
        outboundChannel.getObject().send(MessageBuilder.createMessage(new byte[0], error.getMessageHeaders()));
    }

    private void authenticate(StompHeaderAccessor accessor) {
        String authorization = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
        accessor.removeNativeHeader(HttpHeaders.AUTHORIZATION);

        if (authorization == null || !authorization.startsWith("Bearer ") || accessor.getSessionId() == null) {
            throw new MessageDeliveryException("Authentication required");
        }

        AccessTokenIdentity identity = accessTokenApi.authenticate(authorization.substring(7))
                .orElseThrow(() -> new MessageDeliveryException("Authentication required"));

        accessor.setUser(new ChatSocketPrincipal(identity));
        socketSessions.register(accessor.getSessionId(), identity);
    }

    private void requireTeamMember(UUID teamId, UUID userId) {
        if (teamId == null || !teamApi.isMember(teamId, userId)) {
            throw new MessageDeliveryException("You do not have access to this chat destination");
        }
    }
}
