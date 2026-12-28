package com.yavor.server.notification.api;

public record NotificationMetrics(long pending, long sent, long failed, long skipped) {
}
