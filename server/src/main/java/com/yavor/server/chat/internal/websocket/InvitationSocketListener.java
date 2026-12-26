package com.yavor.server.chat.internal.websocket;

import com.yavor.server.team.event.TeamInvitationChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;
import java.util.UUID;

@Component
public class InvitationSocketListener {
    private static final Logger log = LoggerFactory.getLogger(InvitationSocketListener.class);
    private final SimpMessagingTemplate messaging;

    public InvitationSocketListener(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    @TransactionalEventListener
    public void onInvitationChanged(TeamInvitationChangedEvent event) {
        send(event.recipientId());
        if (!event.recipientId().equals(event.inviterId())) send(event.inviterId());
    }

    private void send(UUID userId) {
        try {
            messaging.convertAndSendToUser(userId.toString(), ChatDestinations.INVITATION_DESTINATION,
                    Map.of("type", "INVITATIONS_CHANGED"));
        } catch (RuntimeException exception) {
            // REST remains authoritative if a live notification cannot be delivered.
            log.warn("Could not send invitation refresh signal", exception);
        }
    }
}
