package com.yavor.server.task.api;

import java.time.Instant;

public interface TaskMetricsApi {

    TaskMetrics getMetrics(Instant now);
}
