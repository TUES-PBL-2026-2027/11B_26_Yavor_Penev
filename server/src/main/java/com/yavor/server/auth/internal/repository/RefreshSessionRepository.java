package com.yavor.server.auth.internal.repository;

import com.yavor.server.auth.internal.entity.RefreshSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshSessionRepository extends JpaRepository<RefreshSession, UUID> {

    Optional<RefreshSession> findByTokenHash(String tokenHash);

    @Query("SELECT s.user.id FROM RefreshSession s WHERE s.tokenHash = :tokenHash")
    Optional<UUID> findUserIdByTokenHash(@Param("tokenHash") String tokenHash);

    @Query("""
            SELECT new com.yavor.server.auth.internal.repository.UserSessionActivity(
                s.user.id, MAX(COALESCE(s.lastUsedAt, s.createdAt)),
                SUM(CASE WHEN s.revokedAt IS NULL AND s.expiresAt > :now THEN 1L ELSE 0L END)
            ) FROM RefreshSession s WHERE s.user.id IN :userIds GROUP BY s.user.id
            """)
    List<UserSessionActivity> findUserSessionActivity(@Param("userIds") Collection<UUID> userIds, @Param("now") Instant now);

    @Query("""
            SELECT COUNT(s) FROM RefreshSession s WHERE s.revokedAt IS NULL AND s.expiresAt > :now
            AND s.user.active = true AND s.user.emailVerifiedAt IS NOT NULL
            """)
    long countActiveSessions(@Param("now") Instant now);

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
