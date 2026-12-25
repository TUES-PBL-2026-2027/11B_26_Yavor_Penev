package com.yavor.server.chat.internal.dto.response;

import java.time.Instant;
import java.util.UUID;

public record ChatMessageResponse(
        UUID messageId,
        UUID teamId,
        UUID senderUserId,
        String senderName,
        String content,
        Instant createdAt,
        Instant editedAt,
        Instant deletedAt
) {
}
