package com.yavor.server.chat.internal.controller;

import com.yavor.server.chat.internal.dto.request.ChatMessageRequest;
import com.yavor.server.chat.internal.dto.response.ChatHistoryResponse;
import com.yavor.server.chat.internal.dto.response.ChatMessageResponse;
import com.yavor.server.chat.internal.service.ChatMessageService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/chat/messages")
public class ChatController {

    private final ChatMessageService chatMessageService;

    public ChatController(ChatMessageService chatMessageService) {
        this.chatMessageService = chatMessageService;
    }

    @GetMapping
    public ResponseEntity<ChatHistoryResponse> getHistory(
            @PathVariable UUID teamId,
            @AuthenticationPrincipal UUID userId,
            @RequestParam(required = false) UUID before,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit
    ) {
        return ResponseEntity.status(HttpStatus.OK).body(chatMessageService.getHistory(teamId, userId, before, limit));
    }

    @PostMapping
    public ResponseEntity<ChatMessageResponse> sendMessage(@PathVariable UUID teamId, @AuthenticationPrincipal UUID userId, @Valid @RequestBody ChatMessageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatMessageService.sendMessage(teamId, userId, request));
    }

    @PatchMapping("/{messageId}")
    public ResponseEntity<ChatMessageResponse> editMessage(@PathVariable UUID teamId, @PathVariable UUID messageId, @AuthenticationPrincipal UUID userId, @Valid @RequestBody ChatMessageRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(chatMessageService.editMessage(teamId, messageId, userId, request));
    }

    @DeleteMapping("/{messageId}")
    public ResponseEntity<Void> deleteMessage(@PathVariable UUID teamId, @PathVariable UUID messageId, @AuthenticationPrincipal UUID userId) {
        chatMessageService.deleteMessage(teamId, messageId, userId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
