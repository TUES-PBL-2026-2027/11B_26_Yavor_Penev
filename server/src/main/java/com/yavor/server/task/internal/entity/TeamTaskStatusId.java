package com.yavor.server.task.internal.entity;

import com.yavor.server.task.api.TaskStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.UUID;

@Embeddable
@Getter
@Setter
@EqualsAndHashCode
public class TeamTaskStatusId implements Serializable {

    @Column(name = "team_id", nullable = false, updatable = false)
    private UUID teamId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, updatable = false, length = 16)
    private TaskStatus status;

    public TeamTaskStatusId() {
    }

    public TeamTaskStatusId(UUID teamId, TaskStatus status) {
        this.teamId = teamId;
        this.status = status;
    }
}
