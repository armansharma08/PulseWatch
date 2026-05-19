package com.pulsewatch.dto;

import java.util.UUID;

public record UptimeSummary(
        UUID monitorId,
        double uptimePercentage30Days,
        double averageResponseTimeMillis,
        long totalChecks,
        long failedChecks,
        long openIncidents
) {
}
