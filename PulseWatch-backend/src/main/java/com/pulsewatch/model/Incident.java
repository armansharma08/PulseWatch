package com.pulsewatch.model;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public record Incident(
        UUID id,
        UUID monitorId,
        Instant startedAt,
        Instant resolvedAt,
        MonitorStatus status,
        FailureType failureType,
        String summary
) {
    public boolean open() {
        return resolvedAt == null;
    }

    public long downtimeSeconds() {
        Instant end = resolvedAt == null ? Instant.now() : resolvedAt;
        return Duration.between(startedAt, end).toSeconds();
    }

    public Incident resolve(Instant resolvedAt) {
        return new Incident(id, monitorId, startedAt, resolvedAt, MonitorStatus.UP, failureType,
                summary + " Resolved at " + resolvedAt + ".");
    }
}
