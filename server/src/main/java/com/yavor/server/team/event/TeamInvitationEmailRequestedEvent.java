package com.yavor.server.team.event;

import java.util.UUID;

public record TeamInvitationEmailRequestedEvent(UUID recipientUserId, String email, String teamName, String inviterName, String invitationLink, long expirationDays) {

    @Override
    public String toString() {
        return "TeamInvitationEmailRequestedEvent[recipientUserId=" + recipientUserId + "]";
    }
}
