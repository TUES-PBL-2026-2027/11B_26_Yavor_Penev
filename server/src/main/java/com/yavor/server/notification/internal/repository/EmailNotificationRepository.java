package com.yavor.server.notification.internal.repository;

import com.yavor.server.notification.internal.entity.EmailNotification;
import com.yavor.server.notification.internal.entity.NotificationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EmailNotificationRepository extends JpaRepository<EmailNotification, UUID> {

    long countByStatus(NotificationStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT n FROM EmailNotification n WHERE n.id = :id")
    Optional<EmailNotification> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            SELECT n.id FROM EmailNotification n
            WHERE n.status = :status AND n.nextAttemptAt <= :now
            ORDER BY n.nextAttemptAt, n.createdAt, n.id
            """)
    List<UUID> findReadyIds(@Param("status") NotificationStatus status, @Param("now") Instant now, Pageable pageable);

    @Modifying
    @Query(value = """
            INSERT INTO email_notifications (user_id, task_id, notification_type, due_at, created_at, next_attempt_at)
            VALUES (:userId, :taskId, :type, :dueAt, :now, :now)
            ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    void enqueueReminder(@Param("userId") UUID userId, @Param("taskId") UUID taskId, @Param("type") String type,
                         @Param("dueAt") Instant dueAt, @Param("now") Instant now);
}
