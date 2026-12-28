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
@Table(name = "notification_preferences")
public class NotificationPreferences {

    @Id
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "task_assignment_enabled", nullable = false)
    @ColumnDefault("true")
    private boolean taskAssignmentEnabled = true;

    @Column(name = "deadline_reminder_enabled", nullable = false)
    @ColumnDefault("true")
    private boolean deadlineReminderEnabled = true;

    @Column(name = "updated_at", nullable = false)
    @ColumnDefault("now()")
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    public void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
