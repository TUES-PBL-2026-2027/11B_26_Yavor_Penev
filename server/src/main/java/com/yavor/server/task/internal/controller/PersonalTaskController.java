package com.yavor.server.task.internal.controller;

import com.yavor.server.task.internal.dto.request.TaskFilterRequest;
import com.yavor.server.task.internal.dto.response.TaskPageResponse;
import com.yavor.server.task.internal.service.TaskQueryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tasks")
public class PersonalTaskController {

    private final TaskQueryService taskQueryService;

    public PersonalTaskController(TaskQueryService taskQueryService) {
        this.taskQueryService = taskQueryService;
    }

    @GetMapping("/me")
    public ResponseEntity<TaskPageResponse> getPersonalTasks(
            @AuthenticationPrincipal UUID userId,
            @RequestParam(required = false) UUID teamId,
            @Valid @ModelAttribute TaskFilterRequest filters
    ) {
        return ResponseEntity.status(HttpStatus.OK).body(taskQueryService.getPersonalTasks(userId, teamId, filters));
    }
}
