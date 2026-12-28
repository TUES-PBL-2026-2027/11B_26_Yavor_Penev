package com.yavor.server.chat.internal.websocket;

import com.yavor.server.auth.api.AccessTokenApi;
import com.yavor.server.auth.api.AccessTokenIdentity;
import com.yavor.server.team.api.TeamApi;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ChatOutboundInterceptor implements ChannelInterceptor {

    private final AccessTokenApi accessTokenApi;
    private final TeamApi teamApi;
    private final ChatSocketSessions socketSessions;

    public ChatOutboundInterceptor(AccessTokenApi accessTokenApi, TeamApi teamApi, ChatSocketSessions socketSessions) {
        this.accessTokenApi = accessTokenApi;
        this.teamApi = teamApi;
        this.socketSessions = socketSessions;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        if (SimpMessageHeaderAccessor.getMessageType(message.getHeaders()) != SimpMessageType.MESSAGE) {
            return message;
        }

        String sessionId = SimpMessageHeaderAccessor.getSessionId(message.getHeaders());
        AccessTokenIdentity identity = socketSessions.find(sessionId);

        // Recheck the session and membership before delivering to an existing subscription.
        if (identity == null || !accessTokenApi.isActive(identity)) {
            return null;
        }

        String destination = SimpMessageHeaderAccessor.getDestination(message.getHeaders());

        if (destination != null && destination.startsWith(ChatDestinations.ERROR_DESTINATION + "-user")) {
            return message;
        }

        if (destination != null && destination.equals(ChatDestinations.INVITATION_DESTINATION + "-user" + sessionId)) {
            return message;
        }

        UUID teamId = ChatDestinations.topicTeamId(destination);
        return teamId != null && teamApi.isMember(teamId, identity.userId()) ? message : null;
    }
}
