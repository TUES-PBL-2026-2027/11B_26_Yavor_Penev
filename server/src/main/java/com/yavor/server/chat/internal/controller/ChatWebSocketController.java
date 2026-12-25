package com.yavor.server.chat.internal.controller;

import com.yavor.server.auth.api.AccessTokenApi;
import com.yavor.server.chat.internal.dto.request.ChatMessageRequest;
import com.yavor.server.chat.internal.dto.response.ChatErrorResponse;
import com.yavor.server.chat.internal.service.ChatMessageService;
import com.yavor.server.chat.internal.websocket.ChatDestinations;
import com.yavor.server.chat.internal.websocket.ChatSocketPrincipal;
import com.yavor.server.exception.custom.ApiException;
import com.yavor.server.exception.custom.InvalidSessionException;
import jakarta.validation.Valid;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.UUID;

@Controller
public class ChatWebSocketController {

    private final ChatMessageService chatMessageService;
    private final AccessTokenApi accessTokenApi;

    public ChatWebSocketController(ChatMessageService chatMessageService, AccessTokenApi accessTokenApi) {
        this.chatMessageService = chatMessageService;
        this.accessTokenApi = accessTokenApi;
    }

    @MessageMapping("/teams/{teamId}/chat/messages")
    public void sendMessage(@DestinationVariable UUID teamId, Principal principal, @Valid @Payload ChatMessageRequest request) {
        if (!(principal instanceof ChatSocketPrincipal user) || !accessTokenApi.isActive(user.identity())) {
            throw new InvalidSessionException("Invalid or expired session");
        }

        chatMessageService.sendMessage(teamId, user.identity().userId(), request);
    }

    @MessageExceptionHandler(ApiException.class)
    @SendToUser(value = ChatDestinations.ERROR_DESTINATION, broadcast = false)
    public ChatErrorResponse handleApiException(ApiException exception) {
        return new ChatErrorResponse(exception.getStatus().value(), exception.getMessage());
    }

    @MessageExceptionHandler({MethodArgumentNotValidException.class, MessageConversionException.class})
    @SendToUser(value = ChatDestinations.ERROR_DESTINATION, broadcast = false)
    public ChatErrorResponse handleInvalidMessage() {
        return new ChatErrorResponse(400, "Invalid chat message");
    }
}
