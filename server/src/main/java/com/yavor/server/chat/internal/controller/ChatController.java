package com.yavor.server.chat.internal.controller;

import com.yavor.server.chat.internal.dto.request.ChatMessageRequest;
import com.yavor.server.chat.internal.dto.response.ChatHistoryResponse;
import com.yavor.server.chat.internal.dto.response.ChatMessageResponse;
import com.yavor.server.chat.internal.service.ChatMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Tag(name = "Chat")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/teams/{teamId}/chat/messages")
public class ChatController {

    private final ChatMessageService chatMessageService;

    public ChatController(ChatMessageService chatMessageService) {
        this.chatMessageService = chatMessageService;
    }

    @Operation(summary = "Returns a chronological page of chat messages", description = "Required permission: OWNER, MANAGER, MEMBER.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping
    public ResponseEntity<ChatHistoryResponse> getHistory(
            @PathVariable UUID teamId,
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @RequestParam(required = false) UUID before,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit
    ) {
        return ResponseEntity.status(HttpStatus.OK).body(chatMessageService.getHistory(teamId, userId, before, limit));
    }

    @Operation(summary = "Creates and broadcasts a message to the team", description = "Required permission: OWNER, MANAGER, MEMBER.")
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @PostMapping
    public ResponseEntity<ChatMessageResponse> sendMessage(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @Valid @RequestBody ChatMessageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatMessageService.sendMessage(teamId, userId, request));
    }

    @Operation(summary = "Edits and broadcasts a message owned by the caller", description = "Required permission: Message sender and current team member.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PatchMapping("/{messageId}")
    public ResponseEntity<ChatMessageResponse> editMessage(@PathVariable UUID teamId, @PathVariable UUID messageId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @Valid @RequestBody ChatMessageRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(chatMessageService.editMessage(teamId, messageId, userId, request));
    }

    @Operation(summary = "Soft-deletes and broadcasts a message owned by the caller", description = "Required permission: Message sender and current team member.")
    @ApiResponse(responseCode = "204", description = "No Content", content = @Content)
    @DeleteMapping("/{messageId}")
    public ResponseEntity<Void> deleteMessage(@PathVariable UUID teamId, @PathVariable UUID messageId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        chatMessageService.deleteMessage(teamId, messageId, userId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
