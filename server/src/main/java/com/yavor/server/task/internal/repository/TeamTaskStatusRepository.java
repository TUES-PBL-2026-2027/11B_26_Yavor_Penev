package com.yavor.server.task.internal.repository;

import com.yavor.server.task.internal.entity.TeamTaskStatus;
import com.yavor.server.task.internal.entity.TeamTaskStatusId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface TeamTaskStatusRepository extends JpaRepository<TeamTaskStatus, TeamTaskStatusId> {

    @Query("SELECT s FROM TeamTaskStatus s WHERE s.id.teamId = :teamId")
    List<TeamTaskStatus> findAllByTeamId(@Param("teamId") UUID teamId);
}
