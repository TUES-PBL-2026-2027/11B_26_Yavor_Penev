package com.yavor.server.task.internal.controller;

import com.yavor.server.task.internal.dto.request.*;
import com.yavor.server.task.internal.dto.response.TaskPageResponse;
import com.yavor.server.task.internal.dto.response.TaskResponse;
import com.yavor.server.task.internal.dto.response.TeamTaskStatistics;
import com.yavor.server.task.internal.service.TaskQueryService;
import com.yavor.server.task.internal.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Tag(name = "Task")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/teams/{teamId}/tasks")
public class TaskController {

    private final TaskService taskService;
    private final TaskQueryService taskQueryService;

    public TaskController(TaskService taskService, TaskQueryService taskQueryService) {
        this.taskService = taskService;
        this.taskQueryService = taskQueryService;
    }

    @Operation(summary = "Creates a task in TODO", description = "Required permission: OWNER, MANAGER.")
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true)
    @PostMapping
    public ResponseEntity<TaskResponse> createTask(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @Valid @RequestBody CreateTaskRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(taskService.createTask(teamId, userId, request));
    }

    @Operation(summary = "Lists team tasks with filters, sorting and pagination", description = "Required permission: OWNER, MANAGER, MEMBER. The deadline range must be valid; unassigned=true cannot be combined with assigneeUserId.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping
    public ResponseEntity<TaskPageResponse> getTeamTasks(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @Valid @ParameterObject @ModelAttribute TaskFilterRequest filters) {
        return ResponseEntity.status(HttpStatus.OK).body(taskQueryService.getTeamTasks(teamId, userId, filters));
    }

    @Operation(summary = "Returns aggregated team task statistics", description = "Required permission: OWNER, MANAGER, MEMBER.")
    @GetMapping("/statistics")
    public TeamTaskStatistics getTeamStatistics(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return taskQueryService.getTeamStatistics(teamId, userId);
    }

    @Operation(summary = "Returns a task in the team", description = "Required permission: OWNER, MANAGER, MEMBER.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping("/{taskId}")
    public ResponseEntity<TaskResponse> getTask(@PathVariable UUID teamId, @PathVariable UUID taskId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(taskQueryService.getTask(teamId, taskId, userId));
    }

    @Operation(summary = "Updates selected task fields and the deadline", description = "Required permission: OWNER, MANAGER. At least one change is required. Do not combine dueAt with clearDeadline=true.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PatchMapping("/{taskId}")
    public ResponseEntity<TaskResponse> updateTask(@PathVariable UUID teamId, @PathVariable UUID taskId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @Valid @RequestBody UpdateTaskRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(taskService.updateTask(teamId, taskId, userId, request));
    }

    @Operation(summary = "Assigns or reassigns a task to a team member", description = "Required permission: OWNER, MANAGER.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PatchMapping("/{taskId}/assignee")
    public ResponseEntity<TaskResponse> assignTask(@PathVariable UUID teamId, @PathVariable UUID taskId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @Valid @RequestBody AssignTaskRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(taskService.assignTask(teamId, taskId, userId, request));
    }

    @Operation(summary = "Removes the task assignee", description = "Required permission: OWNER, MANAGER.")
    @ApiResponse(responseCode = "204", description = "No Content", content = @Content)
    @DeleteMapping("/{taskId}/assignee")
    public ResponseEntity<Void> unassignTask(@PathVariable UUID teamId, @PathVariable UUID taskId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        taskService.unassignTask(teamId, taskId, userId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @Operation(summary = "Moves a task to an enabled status", description = "Required permission: OWNER, MANAGER, or assigned MEMBER (except APPROVED). APPROVED requires OWNER or MANAGER and a current status of IN_REVIEW. If APPROVED is enabled, DONE requires prior APPROVED.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PatchMapping("/{taskId}/status")
    public ResponseEntity<TaskResponse> updateTaskStatus(@PathVariable UUID teamId, @PathVariable UUID taskId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @Valid @RequestBody UpdateTaskStatusRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(taskService.updateTaskStatus(teamId, taskId, userId, request));
    }

    @Operation(summary = "Approves an IN_REVIEW task when APPROVED is enabled", description = "Required permission: OWNER, MANAGER.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PostMapping("/{taskId}/approve")
    public ResponseEntity<TaskResponse> approveTask(@PathVariable UUID teamId, @PathVariable UUID taskId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(taskService.approveTask(teamId, taskId, userId));
    }

    @Operation(summary = "Deletes a task", description = "Required permission: OWNER, MANAGER.")
    @ApiResponse(responseCode = "204", description = "No Content", content = @Content)
    @DeleteMapping("/{taskId}")
    public ResponseEntity<Void> deleteTask(@PathVariable UUID teamId, @PathVariable UUID taskId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        taskService.deleteTask(teamId, taskId, userId);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }
}
