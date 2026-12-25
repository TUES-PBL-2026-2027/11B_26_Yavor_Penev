package com.yavor.server.task.internal.controller;

import com.yavor.server.task.internal.dto.request.ConfigureKanbanRequest;
import com.yavor.server.task.internal.dto.response.KanbanResponse;
import com.yavor.server.task.internal.service.KanbanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Tag(name = "Task")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/teams/{teamId}/kanban/statuses")
public class KanbanController {

    private final KanbanService kanbanService;

    public KanbanController(KanbanService kanbanService) {
        this.kanbanService = kanbanService;
    }

    @Operation(summary = "Returns enabled and available Kanban statuses", description = "Required permission: OWNER, MANAGER, MEMBER.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping
    public ResponseEntity<KanbanResponse> getStatuses(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(kanbanService.getStatuses(teamId, userId));
    }

    @Operation(summary = "Replaces the team's enabled Kanban statuses", description = "Required permission: OWNER. APPROVED requires IN_REVIEW. Move tasks out of a status before disabling it.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @PutMapping
    public ResponseEntity<KanbanResponse> configureStatuses(@PathVariable UUID teamId, @Parameter(hidden = true) @AuthenticationPrincipal UUID userId, @Valid @RequestBody ConfigureKanbanRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(kanbanService.configureStatuses(teamId, userId, request));
    }
}
