package com.yavor.server.chat.internal.service;

import com.yavor.server.chat.internal.dto.response.ChatMessageEvent;
import com.yavor.server.chat.internal.dto.response.ChatMessageEventType;
import com.yavor.server.chat.internal.dto.response.ChatMessageResponse;
import com.yavor.server.chat.internal.websocket.ChatDestinations;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class ChatMessagePublisher {

    private static final Logger logger = LoggerFactory.getLogger(ChatMessagePublisher.class);

    private final SimpMessagingTemplate messagingTemplate;

    public ChatMessagePublisher(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void publishAfterCommit(ChatMessageEventType type, ChatMessageResponse message) {
        // Broadcast only messages that have been committed to the chat history.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    messagingTemplate.convertAndSend(ChatDestinations.teamTopic(message.teamId()), new ChatMessageEvent(type, message));
                } catch (MessagingException exception) {
                    logger.warn("Could not broadcast committed chat message {} ({})", message.messageId(), exception.getClass().getSimpleName());
                }
            }
        });
    }
}
