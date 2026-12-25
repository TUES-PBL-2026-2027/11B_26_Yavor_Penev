package com.yavor.server.chat.internal.dto.response;

import java.util.List;
import java.util.UUID;

public record ChatHistoryResponse(
        List<ChatMessageResponse> messages,
        boolean hasMore,
        UUID nextBefore
) {
}
