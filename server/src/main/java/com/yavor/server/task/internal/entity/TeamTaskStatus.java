package com.yavor.server.task.internal.entity;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "team_task_statuses")
public class TeamTaskStatus {

    @EmbeddedId
    private TeamTaskStatusId id;
}
