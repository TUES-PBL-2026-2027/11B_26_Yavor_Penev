package com.yavor.server.chat.internal.websocket;

import com.yavor.server.auth.api.AccessTokenIdentity;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ChatSocketSessions {

    private final Map<String, AccessTokenIdentity> sessions = new ConcurrentHashMap<>();

    public void register(String sessionId, AccessTokenIdentity identity) {
        sessions.put(sessionId, identity);
    }

    public AccessTokenIdentity find(String sessionId) {
        return sessionId == null ? null : sessions.get(sessionId);
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        sessions.remove(event.getSessionId());
    }
}
