package com.yavor.server.admin.internal.dto.response;

public record SystemMetricsResponse(long uptimeSeconds, long heapUsedBytes, long heapMaxBytes, int availableProcessors) {
}
