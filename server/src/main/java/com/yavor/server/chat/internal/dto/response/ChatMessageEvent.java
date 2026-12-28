package com.yavor.server.chat.internal.dto.response;

public record ChatMessageEvent(
        ChatMessageEventType type,
        ChatMessageResponse message
) {
}
