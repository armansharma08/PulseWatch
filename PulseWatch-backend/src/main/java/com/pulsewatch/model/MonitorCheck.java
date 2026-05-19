package com.pulsewatch.model;

import java.time.Instant;
import java.util.UUID;

public record MonitorCheck(
        UUID id,
        UUID monitorId,
        Instant checkedAt,
        MonitorStatus status,
        FailureType failureType,
        int httpStatusCode,
        long responseTimeMillis,
        String message
) {
}
