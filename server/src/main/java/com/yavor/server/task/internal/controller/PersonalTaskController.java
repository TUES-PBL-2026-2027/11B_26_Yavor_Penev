package com.yavor.server.task.internal.controller;

import com.yavor.server.task.internal.dto.request.TaskFilterRequest;
import com.yavor.server.task.internal.dto.response.TaskPageResponse;
import com.yavor.server.task.internal.service.TaskQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
@RequestMapping("/api/v1/tasks")
public class PersonalTaskController {

    private final TaskQueryService taskQueryService;

    public PersonalTaskController(TaskQueryService taskQueryService) {
        this.taskQueryService = taskQueryService;
    }

    @Operation(summary = "Lists tasks assigned to the current user across their teams", description = "The deadline range must be valid. A supplied teamId requires current membership. If supplied, assigneeUserId must match the current user. The unassigned filter cannot be true.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping("/me")
    public ResponseEntity<TaskPageResponse> getPersonalTasks(
            @Parameter(hidden = true) @AuthenticationPrincipal UUID userId,
            @RequestParam(required = false) UUID teamId,
            @Valid @ParameterObject @ModelAttribute TaskFilterRequest filters
    ) {
        return ResponseEntity.status(HttpStatus.OK).body(taskQueryService.getPersonalTasks(userId, teamId, filters));
    }
}
