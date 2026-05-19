package com.pulsewatch.model;

import java.time.Instant;
import java.util.UUID;

public record Monitor(
        UUID id,
        String name,
        String url,
        int expectedStatusCode,
        long timeoutMillis,
        long checkIntervalSeconds,
        String expectedKeyword,
        boolean sslCheckEnabled,
        MonitorStatus status,
        Instant createdAt,
        Instant lastCheckedAt
) {
    public Monitor withStatus(MonitorStatus nextStatus, Instant checkedAt) {
        return new Monitor(id, name, url, expectedStatusCode, timeoutMillis, checkIntervalSeconds,
                expectedKeyword, sslCheckEnabled, nextStatus, createdAt, checkedAt);
    }
}
