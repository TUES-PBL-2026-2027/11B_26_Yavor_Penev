package com.yavor.server.notification.internal.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Setter
@Table(name = "email_notifications")
public class EmailNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    @ColumnDefault("gen_random_uuid()")
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "task_id", updatable = false)
    private UUID taskId;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false, updatable = false, length = 32)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    @ColumnDefault("'PENDING'")
    private NotificationStatus status = NotificationStatus.PENDING;

    @Column(name = "due_at", updatable = false)
    private Instant dueAt;

    @Column(name = "attempt_count", nullable = false)
    @ColumnDefault("0")
    private int attemptCount;

    @Column(name = "next_attempt_at", nullable = false)
    @ColumnDefault("now()")
    private Instant nextAttemptAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @ColumnDefault("now()")
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;
}
