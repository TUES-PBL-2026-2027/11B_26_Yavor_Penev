package com.yavor.server.task.internal.repository;

import com.yavor.server.task.api.TaskStatus;
import com.yavor.server.task.internal.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID>, JpaSpecificationExecutor<Task> {

    @Query("SELECT t.assigneeUserId AS assigneeUserId, t.status AS status, COUNT(t) AS taskCount FROM Task t WHERE t.teamId = :teamId GROUP BY t.assigneeUserId, t.status")
    List<StatisticsRow> summarizeTeam(@Param("teamId") UUID teamId);

    interface StatisticsRow {
        UUID getAssigneeUserId();
        TaskStatus getStatus();
        long getTaskCount();
    }

    long countByTeamIdAndDueAtBeforeAndStatusNot(UUID teamId, Instant now, TaskStatus status);

    Optional<Task> findByIdAndTeamId(UUID taskId, UUID teamId);

    boolean existsByTeamIdAndStatus(UUID teamId, TaskStatus status);
    long countByStatus(TaskStatus status);
    long countByStatusNot(TaskStatus status);
    long countByDueAtBeforeAndStatusNot(Instant dueAt, TaskStatus status);

    List<Task> findAllByTeamIdAndAssigneeUserId(UUID teamId, UUID assigneeUserId);

    @Query("""
            SELECT t FROM Task t
            WHERE t.assigneeUserId IS NOT NULL AND t.status <> :doneStatus
            AND t.dueAt >= :from AND t.dueAt < :to
            ORDER BY t.dueAt, t.id
            """)
    List<Task> findAssignedTasksDueBetween(@Param("from") Instant from, @Param("to") Instant to, @Param("doneStatus") TaskStatus doneStatus);

    @Query("""
            SELECT t FROM Task t
            WHERE t.assigneeUserId IS NOT NULL AND t.status <> :doneStatus AND t.dueAt < :now
            ORDER BY t.dueAt, t.id
            """)
    List<Task> findOverdueAssignedTasks(@Param("now") Instant now, @Param("doneStatus") TaskStatus doneStatus);
}
