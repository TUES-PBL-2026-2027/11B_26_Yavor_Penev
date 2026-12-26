package com.yavor.server.task.api;

public record TaskMetrics(long totalTasks, long openTasks, long completedTasks, long overdueTasks) {
}
