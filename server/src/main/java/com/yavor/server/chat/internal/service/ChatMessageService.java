package com.yavor.server.chat.internal.service;

import com.yavor.server.auth.api.AuthApi;
import com.yavor.server.auth.api.UserSummary;
import com.yavor.server.chat.api.ChatMetrics;
import com.yavor.server.chat.api.ChatMetricsApi;
import com.yavor.server.chat.internal.dto.request.ChatMessageRequest;
import com.yavor.server.chat.internal.dto.response.ChatHistoryResponse;
import com.yavor.server.chat.internal.dto.response.ChatMessageEventType;
import com.yavor.server.chat.internal.dto.response.ChatMessageResponse;
import com.yavor.server.chat.internal.entity.ChatMessage;
import com.yavor.server.chat.internal.repository.ChatMessageRepository;
import com.yavor.server.exception.custom.AccessDeniedException;
import com.yavor.server.exception.custom.InvalidRequestException;
import com.yavor.server.exception.custom.ResourceNotFoundException;
import com.yavor.server.team.api.TeamApi;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ChatMessageService implements ChatMetricsApi {

    private final ChatMessageRepository chatMessageRepository;
    private final TeamApi teamApi;
    private final AuthApi authApi;
    private final ChatMessagePublisher chatMessagePublisher;

    public ChatMessageService(ChatMessageRepository chatMessageRepository, TeamApi teamApi, AuthApi authApi, ChatMessagePublisher chatMessagePublisher) {
        this.chatMessageRepository = chatMessageRepository;
        this.teamApi = teamApi;
        this.authApi = authApi;
        this.chatMessagePublisher = chatMessagePublisher;
    }

    @Transactional(readOnly = true)
    public ChatHistoryResponse getHistory(UUID teamId, UUID userId, UUID before, int limit) {
        requireMember(teamId, userId);
        PageRequest pageRequest = PageRequest.of(0, limit + 1);
        List<ChatMessage> messages;

        if (before == null) {
            messages = chatMessageRepository.findLatestMessages(teamId, pageRequest);
        } else {
            ChatMessage cursor = getMessage(teamId, before);
            messages = chatMessageRepository.findMessagesBefore(teamId, cursor.getCreatedAt(), cursor.getId(), pageRequest);
        }

        boolean hasMore = messages.size() > limit;
        List<ChatMessage> page = new ArrayList<>(messages.subList(0, Math.min(messages.size(), limit)));
        Collections.reverse(page);
        UUID nextBefore = hasMore ? page.getFirst().getId() : null;

        return new ChatHistoryResponse(toResponses(page), hasMore, nextBefore);
    }

    @Override
    @Transactional(readOnly = true)
    public ChatMetrics getMetrics(Instant now) {
        return new ChatMetrics(chatMessageRepository.countByDeletedAtIsNull(),
                chatMessageRepository.countByCreatedAtGreaterThanEqualAndDeletedAtIsNull(now.minus(24, ChronoUnit.HOURS)));
    }

    @Transactional
    public ChatMessageResponse sendMessage(UUID teamId, UUID userId, ChatMessageRequest request) {
        teamApi.lockTeamForUpdate(teamId);
        requireMember(teamId, userId);

        ChatMessage message = new ChatMessage();
        message.setTeamId(teamId);
        message.setSenderUserId(userId);
        message.setContent(request.content().strip());

        ChatMessageResponse response = toResponse(chatMessageRepository.saveAndFlush(message));
        chatMessagePublisher.publishAfterCommit(ChatMessageEventType.CREATED, response);

        return response;
    }

    @Transactional
    public ChatMessageResponse editMessage(UUID teamId, UUID messageId, UUID userId, ChatMessageRequest request) {
        teamApi.lockTeamForUpdate(teamId);
        requireMember(teamId, userId);
        ChatMessage message = getMessage(teamId, messageId);
        requireSender(message, userId);

        if (message.getDeletedAt() != null) {
            throw new InvalidRequestException("Deleted messages cannot be edited");
        }

        String content = request.content().strip();

        if (message.getContent().equals(content)) {
            return toResponse(message);
        }

        message.setContent(content);
        message.setEditedAt(Instant.now());
        chatMessageRepository.flush();

        ChatMessageResponse response = toResponse(message);
        chatMessagePublisher.publishAfterCommit(ChatMessageEventType.UPDATED, response);

        return response;
    }

    @Transactional
    public void deleteMessage(UUID teamId, UUID messageId, UUID userId) {
        teamApi.lockTeamForUpdate(teamId);
        requireMember(teamId, userId);
        ChatMessage message = getMessage(teamId, messageId);
        requireSender(message, userId);

        if (message.getDeletedAt() != null) {
            return;
        }

        message.setContent(null);
        message.setDeletedAt(Instant.now());
        chatMessageRepository.flush();
        chatMessagePublisher.publishAfterCommit(ChatMessageEventType.DELETED, toResponse(message));
    }

    private ChatMessage getMessage(UUID teamId, UUID messageId) {
        return chatMessageRepository.findByIdAndTeamId(messageId, teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Chat message not found"));
    }

    private void requireMember(UUID teamId, UUID userId) {
        if (!teamApi.isMember(teamId, userId)) {
            if (teamApi.findTeamById(teamId).isEmpty()) {
                throw new ResourceNotFoundException("Team not found");
            }

            throw new AccessDeniedException("You are not a member of this team");
        }
    }

    private void requireSender(ChatMessage message, UUID userId) {
        if (!message.getSenderUserId().equals(userId)) {
            throw new AccessDeniedException("You can edit or delete only your own messages");
        }
    }

    private ChatMessageResponse toResponse(ChatMessage message) {
        return toResponses(List.of(message)).getFirst();
    }

    private List<ChatMessageResponse> toResponses(List<ChatMessage> messages) {
        List<UUID> userIds = messages.stream().map(ChatMessage::getSenderUserId).distinct().toList();
        Map<UUID, UserSummary> users = authApi.findUsersByIds(userIds).stream()
                .collect(Collectors.toMap(UserSummary::userId, Function.identity()));

        return messages.stream().map(message -> {
            UserSummary user = users.get(message.getSenderUserId());
            String senderName = user == null ? null : user.firstName() + " " + user.lastName();

            return new ChatMessageResponse(message.getId(), message.getTeamId(), message.getSenderUserId(), senderName,
                    message.getContent(), message.getCreatedAt(), message.getEditedAt(), message.getDeletedAt());
        }).toList();
    }
}
