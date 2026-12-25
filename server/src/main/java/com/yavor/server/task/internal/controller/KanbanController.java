package com.yavor.server.task.internal.controller;

import com.yavor.server.task.internal.dto.request.ConfigureKanbanRequest;
import com.yavor.server.task.internal.dto.response.KanbanResponse;
import com.yavor.server.task.internal.service.KanbanService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/kanban/statuses")
public class KanbanController {

    private final KanbanService kanbanService;

    public KanbanController(KanbanService kanbanService) {
        this.kanbanService = kanbanService;
    }

    @GetMapping
    public ResponseEntity<KanbanResponse> getStatuses(@PathVariable UUID teamId, @AuthenticationPrincipal UUID userId) {
        return ResponseEntity.status(HttpStatus.OK).body(kanbanService.getStatuses(teamId, userId));
    }

    @PutMapping
    public ResponseEntity<KanbanResponse> configureStatuses(@PathVariable UUID teamId, @AuthenticationPrincipal UUID userId, @Valid @RequestBody ConfigureKanbanRequest request) {
        return ResponseEntity.status(HttpStatus.OK).body(kanbanService.configureStatuses(teamId, userId, request));
    }
}
