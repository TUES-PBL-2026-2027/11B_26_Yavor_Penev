package com.yavor.server.admin.internal.controller;

import com.yavor.server.admin.internal.dto.response.AdminMetricsResponse;
import com.yavor.server.admin.internal.service.AdminMetricsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Tag(name = "Admin")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/v1/admin/metrics")
public class AdminMetricsController {

    private final AdminMetricsService adminMetricsService;

    public AdminMetricsController(AdminMetricsService adminMetricsService) {
        this.adminMetricsService = adminMetricsService;
    }

    @Operation(summary = "Returns application and runtime metrics", description = "Required system role: ADMIN.")
    @ApiResponse(responseCode = "200", description = "OK", useReturnTypeSchema = true)
    @GetMapping
    public ResponseEntity<AdminMetricsResponse> getMetrics(@Parameter(hidden = true) @AuthenticationPrincipal UUID administratorId) {
        return ResponseEntity.status(HttpStatus.OK).cacheControl(CacheControl.noStore()).body(adminMetricsService.getMetrics(administratorId));
    }
}
