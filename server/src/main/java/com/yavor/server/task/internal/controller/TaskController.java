package com.yavor.server.task.internal.controller;

import com.yavor.server.task.internal.dto.request.*;
import com.yavor.server.task.internal.dto.response.TaskPageResponse;
import com.yavor.server.task.internal.dto.response.TaskResponse;
import com.yavor.server.task.internal.service.TaskQueryService;
import com.yavor.server.task.internal.service.TaskService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/tasks")
public class TaskController {

    private final TaskService taskService;
    private final TaskQueryService taskQueryService;

    public TaskController(TaskService taskService, TaskQueryService taskQueryService) {
        this.taskService = taskService;
        this.taskQueryService = taskQueryService;
    }

    @PostMapping
    public ResponseEntity<TaskResponse> createTask(@PathVariable UUID teamId, @AuthenticationPrincipal UUID userId, @Valid @RequestBody CreateTaskRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(taskService.createTask(teamId, userId, request));
    }

    @GetMapping
    public ResponseEntity<TaskPageResponse> getTeamTasks(@PathVariable UUID teamId, @AuthenticationPrincipal UUID userId, @Valid @ModelAttribute TaskFilterRequest filters) {
        return ResponseEntity.status(HttpStatus.OK).body(taskQueryService.getTeamTasks(teamId, userId, filters));
    }

    @GetMapping("/{taskId}")
    public ResponseEntity<TaskResponse> getTask(@PathVariable UUID teamId, @PathVariable UUID taskId, @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(taskQueryService.getTask(teamId, taskId, userId));
    }

    @PatchMapping("/{taskId}")
    public ResponseEntity<TaskResponse> updateTask(@PathVariable UUID teamId, @PathVariable UUID taskId, @AuthenticationPrincipal UUID userId, @Valid @RequestBody UpdateTaskRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(taskService.updateTask(teamId, taskId, userId, request));
    }

    @PatchMapping("/{taskId}/assignee")
    public ResponseEntity<TaskResponse> assignTask(@PathVariable UUID teamId, @PathVariable UUID taskId, @AuthenticationPrincipal UUID userId, @Valid @RequestBody AssignTaskRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(taskService.assignTask(teamId, taskId, userId, request));
    }

    @DeleteMapping("/{taskId}/assignee")
    public ResponseEntity<Void> unassignTask(@PathVariable UUID teamId, @PathVariable UUID taskId, @AuthenticationPrincipal UUID userId) {
        taskService.unassignTask(teamId, taskId, userId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @PatchMapping("/{taskId}/status")
    public ResponseEntity<TaskResponse> updateTaskStatus(@PathVariable UUID teamId, @PathVariable UUID taskId, @AuthenticationPrincipal UUID userId, @Valid @RequestBody UpdateTaskStatusRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(taskService.updateTaskStatus(teamId, taskId, userId, request));
    }

    @PostMapping("/{taskId}/approve")
    public ResponseEntity<TaskResponse> approveTask(@PathVariable UUID teamId, @PathVariable UUID taskId, @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(taskService.approveTask(teamId, taskId, userId));
    }

    @DeleteMapping("/{taskId}")
    public ResponseEntity<Void> deleteTask(@PathVariable UUID teamId, @PathVariable UUID taskId, @AuthenticationPrincipal UUID userId) {
        taskService.deleteTask(teamId, taskId, userId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
