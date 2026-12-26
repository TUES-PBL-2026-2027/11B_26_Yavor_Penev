package com.yavor.server.chat.api;

import java.time.Instant;

public interface ChatMetricsApi {

    ChatMetrics getMetrics(Instant now);
}
