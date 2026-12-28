package com.yavor.server.auth.api;

public record AuthMetrics(
        long totalUsers,
        long activeUsers,
        long inactiveUsers,
        long verifiedUsers,
        long administrators,
        long activeSessions
) {
}
