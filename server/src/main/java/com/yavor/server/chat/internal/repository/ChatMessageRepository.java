package com.yavor.server.chat.internal.repository;

import com.yavor.server.chat.internal.entity.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {

    Optional<ChatMessage> findByIdAndTeamId(UUID messageId, UUID teamId);
    long countByDeletedAtIsNull();
    long countByCreatedAtGreaterThanEqualAndDeletedAtIsNull(Instant createdAt);

    @Query("SELECT m FROM ChatMessage m WHERE m.teamId = :teamId ORDER BY m.createdAt DESC, m.id DESC")
    List<ChatMessage> findLatestMessages(@Param("teamId") UUID teamId, Pageable pageable);

    @Query("""
            SELECT m FROM ChatMessage m WHERE m.teamId = :teamId
            AND (m.createdAt < :createdAt OR (m.createdAt = :createdAt AND m.id < :messageId))
            ORDER BY m.createdAt DESC, m.id DESC
            """)
    List<ChatMessage> findMessagesBefore(
            @Param("teamId") UUID teamId,
            @Param("createdAt") Instant createdAt,
            @Param("messageId") UUID messageId,
            Pageable pageable
    );
}
