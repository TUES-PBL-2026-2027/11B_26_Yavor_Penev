package com.yavor.server.chat.internal.websocket;

import java.util.UUID;

public final class ChatDestinations {

    public static final String TOPIC_PREFIX = "/topic/teams/";
    public static final String SEND_PREFIX = "/app/teams/";
    public static final String ERROR_SUBSCRIPTION = "/user/queue/chat-errors";
    public static final String ERROR_DESTINATION = "/queue/chat-errors";

    public static final String INVITATION_DESTINATION = "/queue/invitations";
    public static final String INVITATION_SUBSCRIPTION = "/user" + INVITATION_DESTINATION;

    private ChatDestinations() {
    }

    public static String teamTopic(UUID teamId) {
        return TOPIC_PREFIX + teamId + "/chat";
    }

    public static UUID topicTeamId(String destination) {
        return parseTeamId(destination, TOPIC_PREFIX, "/chat");
    }

    public static UUID sendTeamId(String destination) {
        return parseTeamId(destination, SEND_PREFIX, "/chat/messages");
    }

    private static UUID parseTeamId(String destination, String prefix, String suffix) {
        if (destination == null || destination.length() != prefix.length() + 36 + suffix.length()
                || !destination.startsWith(prefix) || !destination.endsWith(suffix)) {
            return null;
        }

        String id = destination.substring(prefix.length(), destination.length() - suffix.length());

        try {
            UUID teamId = UUID.fromString(id);
            return teamId.toString().equals(id) ? teamId : null;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
