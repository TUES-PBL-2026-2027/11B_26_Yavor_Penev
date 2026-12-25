package com.yavor.server.task.internal.service;

import com.yavor.server.team.event.TeamCreatedEvent;
import com.yavor.server.team.event.TeamMemberRemovedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class TaskLifecycleListener {

    private final KanbanService kanbanService;
    private final TaskService taskService;

    public TaskLifecycleListener(KanbanService kanbanService, TaskService taskService) {
        this.kanbanService = kanbanService;
        this.taskService = taskService;
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onTeamCreated(TeamCreatedEvent event) {
        kanbanService.initializeStatuses(event.teamId());
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onTeamMemberRemoved(TeamMemberRemovedEvent event) {
        // Clear assignments before the deferred membership constraint is checked at commit.
        taskService.unassignMemberTasks(event.teamId(), event.userId());
    }
}
