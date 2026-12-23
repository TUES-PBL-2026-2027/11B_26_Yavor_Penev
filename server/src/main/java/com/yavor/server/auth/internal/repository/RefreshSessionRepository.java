package com.yavor.server.auth.internal.repository;

import com.yavor.server.auth.internal.entity.RefreshSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshSessionRepository extends JpaRepository<RefreshSession, UUID> {

    Optional<RefreshSession> findByTokenHash(String tokenHash);

    @Query("SELECT s.user.id FROM RefreshSession s WHERE s.tokenHash = :tokenHash")
    Optional<UUID> findUserIdByTokenHash(@Param("tokenHash") String tokenHash);

    @Query("""
            SELECT s FROM RefreshSession s JOIN FETCH s.user u
            WHERE s.id = :sessionId AND u.id = :userId
            AND s.revokedAt IS NULL AND s.expiresAt > :now
            AND u.active = true AND u.emailVerifiedAt IS NOT NULL
            """)
    Optional<RefreshSession> findActiveSession(
            @Param("sessionId") UUID sessionId,
            @Param("userId") UUID userId,
            @Param("now") Instant now
    );

    @Modifying
    @Query("UPDATE RefreshSession s SET s.revokedAt = :now WHERE s.user.id = :userId AND s.revokedAt IS NULL")
    void revokeAllByUserId(@Param("userId") UUID userId, @Param("now") Instant now);
}
