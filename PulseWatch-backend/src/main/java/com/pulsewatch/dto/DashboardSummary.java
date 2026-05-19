package com.pulsewatch.dto;

public record DashboardSummary(
        int totalMonitors,
        long upMonitors,
        long downMonitors,
        long degradedMonitors,
        double uptimePercentage30Days,
        double averageResponseTimeMillis,
        long openIncidents
) {
}
