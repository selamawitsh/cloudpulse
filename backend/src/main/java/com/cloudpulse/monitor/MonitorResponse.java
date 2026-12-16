package com.cloudpulse.monitor;

import java.time.Instant;
import java.util.UUID;

public record MonitorResponse(
        UUID id,
        String name,
        String url,
        Monitor.Method httpMethod,
        int expectedStatusCode,
        int intervalSeconds,
        int timeoutSeconds,
        Monitor.Status status,
        Instant lastCheckedAt,
        Instant createdAt) {

    public static MonitorResponse from(Monitor m) {
        return new MonitorResponse(m.getId(), m.getName(), m.getUrl(), m.getHttpMethod(),
                m.getExpectedStatusCode(), m.getIntervalSeconds(), m.getTimeoutSeconds(),
                m.getStatus(), m.getLastCheckedAt(), m.getCreatedAt());
    }
}
