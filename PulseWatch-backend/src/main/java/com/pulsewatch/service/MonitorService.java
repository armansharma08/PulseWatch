package com.pulsewatch.service;

import com.pulsewatch.dto.DashboardSummary;
import com.pulsewatch.dto.MonitorRequest;
import com.pulsewatch.dto.UptimeSummary;
import com.pulsewatch.model.FailureType;
import com.pulsewatch.model.Incident;
import com.pulsewatch.model.Monitor;
import com.pulsewatch.model.MonitorCheck;
import com.pulsewatch.model.MonitorStatus;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class MonitorService {
    private static final int MAX_CHECK_HISTORY = 500;

    private final Map<UUID, Monitor> monitors = new ConcurrentHashMap<>();
    private final Map<UUID, List<MonitorCheck>> checks = new ConcurrentHashMap<>();
    private final Map<UUID, List<Incident>> incidents = new ConcurrentHashMap<>();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public MonitorService() {
        createMonitor(new MonitorRequest("Spring Initializr", "https://start.spring.io", 200, 4000, 60, "Spring", true));
        createMonitor(new MonitorRequest("Example Website", "https://example.com", 200, 4000, 120, "Example", true));
    }

    public List<Monitor> listMonitors() {
        return monitors.values().stream()
                .sorted(Comparator.comparing(Monitor::createdAt).reversed())
                .toList();
    }

    public Monitor getMonitor(UUID monitorId) {
        Monitor monitor = monitors.get(monitorId);
        if (monitor == null) {
            throw new ResponseStatusException(NOT_FOUND, "Monitor not found");
        }
        return monitor;
    }

    public Monitor createMonitor(MonitorRequest request) {
        Monitor monitor = new Monitor(UUID.randomUUID(), request.name(), request.url(), request.expectedStatusCode(),
                request.timeoutMillis(), request.checkIntervalSeconds(), request.expectedKeyword(), request.sslCheckEnabled(),
                MonitorStatus.UNKNOWN, Instant.now(), null);
        monitors.put(monitor.id(), monitor);
        checks.put(monitor.id(), new ArrayList<>());
        incidents.put(monitor.id(), new ArrayList<>());
        return monitor;
    }

    public Monitor updateMonitor(UUID monitorId, MonitorRequest request) {
        Monitor current = getMonitor(monitorId);
        Monitor updated = new Monitor(current.id(), request.name(), request.url(), request.expectedStatusCode(),
                request.timeoutMillis(), request.checkIntervalSeconds(), request.expectedKeyword(), request.sslCheckEnabled(),
                current.status(), current.createdAt(), current.lastCheckedAt());
        monitors.put(monitorId, updated);
        return updated;
    }

    public void deleteMonitor(UUID monitorId) {
        getMonitor(monitorId);
        monitors.remove(monitorId);
        checks.remove(monitorId);
        incidents.remove(monitorId);
    }

    public List<MonitorCheck> listChecks(UUID monitorId) {
        getMonitor(monitorId);
        return checks.getOrDefault(monitorId, List.of()).stream()
                .sorted(Comparator.comparing(MonitorCheck::checkedAt).reversed())
                .toList();
    }

    public List<Incident> listIncidents(UUID monitorId) {
        getMonitor(monitorId);
        return incidents.getOrDefault(monitorId, List.of()).stream()
                .sorted(Comparator.comparing(Incident::startedAt).reversed())
                .toList();
    }

    public MonitorCheck runCheck(UUID monitorId) {
        Monitor monitor = getMonitor(monitorId);
        Instant started = Instant.now();
        MonitorCheck check;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(monitor.url()))
                    .timeout(Duration.ofMillis(monitor.timeoutMillis()))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            long responseTime = Duration.between(started, Instant.now()).toMillis();
            check = classifyResponse(monitor, response.statusCode(), response.body(), responseTime, started);
        } catch (java.net.http.HttpTimeoutException timeoutException) {
            check = failedCheck(monitor, started, FailureType.TIMEOUT, "Request timed out before receiving a response.");
        } catch (IOException | InterruptedException | IllegalArgumentException exception) {
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            check = failedCheck(monitor, started, FailureType.CONNECTION_FAILURE, exception.getMessage());
        }

        recordCheck(monitor, check);
        return check;
    }

    @Scheduled(fixedDelay = 30000)
    public void runDueChecks() {
        Instant now = Instant.now();
        for (Monitor monitor : listMonitors()) {
            if (monitor.lastCheckedAt() == null
                    || monitor.lastCheckedAt().plusSeconds(monitor.checkIntervalSeconds()).isBefore(now)) {
                runCheck(monitor.id());
            }
        }
    }

    public DashboardSummary dashboardSummary() {
        List<MonitorCheck> allChecks = checks.values().stream().flatMap(List::stream).toList();
        long up = monitors.values().stream().filter(monitor -> monitor.status() == MonitorStatus.UP).count();
        long down = monitors.values().stream().filter(monitor -> monitor.status() == MonitorStatus.DOWN).count();
        long degraded = monitors.values().stream().filter(monitor -> monitor.status() == MonitorStatus.DEGRADED).count();
        long open = incidents.values().stream().flatMap(List::stream).filter(Incident::open).count();
        return new DashboardSummary(monitors.size(), up, down, degraded, calculateUptime(allChecks), averageResponseTime(allChecks), open);
    }

    public UptimeSummary uptimeSummary(UUID monitorId) {
        List<MonitorCheck> monitorChecks = listChecks(monitorId);
        long failed = monitorChecks.stream().filter(check -> check.status() == MonitorStatus.DOWN).count();
        long open = listIncidents(monitorId).stream().filter(Incident::open).count();
        return new UptimeSummary(monitorId, calculateUptime(monitorChecks), averageResponseTime(monitorChecks),
                monitorChecks.size(), failed, open);
    }

    public byte[] exportCsv(UUID monitorId) {
        Monitor monitor = getMonitor(monitorId);
        StringBuilder csv = new StringBuilder("monitor_name,url,checked_at,status,failure_type,http_status,response_time_ms,message\n");
        for (MonitorCheck check : listChecks(monitorId)) {
            csv.append(escapeCsv(monitor.name())).append(',')
                    .append(escapeCsv(monitor.url())).append(',')
                    .append(check.checkedAt()).append(',')
                    .append(check.status()).append(',')
                    .append(check.failureType()).append(',')
                    .append(check.httpStatusCode()).append(',')
                    .append(check.responseTimeMillis()).append(',')
                    .append(escapeCsv(check.message())).append('\n');
        }
        return csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    public byte[] exportPdf(UUID monitorId) {
        Monitor monitor = getMonitor(monitorId);
        UptimeSummary summary = uptimeSummary(monitorId);
        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            Document document = new Document();
            PdfWriter.getInstance(document, outputStream);
            document.open();
            document.add(new Paragraph("PulseWatch Monitor Report"));
            document.add(new Paragraph("Monitor: " + monitor.name()));
            document.add(new Paragraph("URL: " + monitor.url()));
            document.add(new Paragraph("30-day uptime: " + String.format("%.2f%%", summary.uptimePercentage30Days())));
            document.add(new Paragraph("Average response: " + String.format("%.0f ms", summary.averageResponseTimeMillis())));
            document.add(new Paragraph(" "));
            PdfPTable table = new PdfPTable(5);
            table.addCell("Checked At");
            table.addCell("Status");
            table.addCell("Failure");
            table.addCell("HTTP");
            table.addCell("Response ms");
            listChecks(monitorId).stream().limit(25).forEach(check -> {
                table.addCell(check.checkedAt().toString());
                table.addCell(check.status().name());
                table.addCell(check.failureType().name());
                table.addCell(String.valueOf(check.httpStatusCode()));
                table.addCell(String.valueOf(check.responseTimeMillis()));
            });
            document.add(table);
            document.close();
            return outputStream.toByteArray();
        } catch (DocumentException | IOException exception) {
            throw new IllegalStateException("Unable to create PDF report", exception);
        }
    }

    private MonitorCheck classifyResponse(Monitor monitor, int statusCode, String body, long responseTime, Instant checkedAt) {
        if (statusCode != monitor.expectedStatusCode()) {
            return new MonitorCheck(UUID.randomUUID(), monitor.id(), checkedAt, MonitorStatus.DOWN, FailureType.HTTP_ERROR,
                    statusCode, responseTime, "Expected HTTP " + monitor.expectedStatusCode() + " but received " + statusCode + ".");
        }
        if (monitor.expectedKeyword() != null && !monitor.expectedKeyword().isBlank() && !body.contains(monitor.expectedKeyword())) {
            return new MonitorCheck(UUID.randomUUID(), monitor.id(), checkedAt, MonitorStatus.DOWN, FailureType.CONTENT_MISMATCH,
                    statusCode, responseTime, "Expected keyword was not found in the response body.");
        }
        if (responseTime > monitor.timeoutMillis() * 0.8) {
            return new MonitorCheck(UUID.randomUUID(), monitor.id(), checkedAt, MonitorStatus.DEGRADED, FailureType.SLOW_RESPONSE,
                    statusCode, responseTime, "Website is reachable but slower than the configured threshold.");
        }
        return new MonitorCheck(UUID.randomUUID(), monitor.id(), checkedAt, MonitorStatus.UP, FailureType.NONE,
                statusCode, responseTime, "Website is reachable and healthy.");
    }

    private MonitorCheck failedCheck(Monitor monitor, Instant checkedAt, FailureType failureType, String message) {
        return new MonitorCheck(UUID.randomUUID(), monitor.id(), checkedAt, MonitorStatus.DOWN, failureType, 0,
                Duration.between(checkedAt, Instant.now()).toMillis(), message == null ? "Website check failed." : message);
    }

    private void recordCheck(Monitor monitor, MonitorCheck check) {
        List<MonitorCheck> monitorChecks = checks.computeIfAbsent(monitor.id(), ignored -> new ArrayList<>());
        monitorChecks.add(check);
        if (monitorChecks.size() > MAX_CHECK_HISTORY) {
            monitorChecks.remove(0);
        }
        monitors.put(monitor.id(), monitor.withStatus(check.status(), check.checkedAt()));
        updateIncidentState(monitor, check);
    }

    private void updateIncidentState(Monitor monitor, MonitorCheck check) {
        List<Incident> monitorIncidents = incidents.computeIfAbsent(monitor.id(), ignored -> new ArrayList<>());
        Incident openIncident = monitorIncidents.stream().filter(Incident::open).findFirst().orElse(null);
        if (check.status() == MonitorStatus.DOWN && openIncident == null) {
            monitorIncidents.add(new Incident(UUID.randomUUID(), monitor.id(), check.checkedAt(), null, MonitorStatus.DOWN,
                    check.failureType(), "Incident opened because " + check.message()));
        }
        if (check.status() == MonitorStatus.UP && openIncident != null) {
            monitorIncidents.remove(openIncident);
            monitorIncidents.add(openIncident.resolve(check.checkedAt()));
        }
    }

    private double calculateUptime(List<MonitorCheck> monitorChecks) {
        Instant cutoff = Instant.now().minus(Duration.ofDays(30));
        List<MonitorCheck> recentChecks = monitorChecks.stream().filter(check -> check.checkedAt().isAfter(cutoff)).toList();
        if (recentChecks.isEmpty()) {
            return 100.0;
        }
        long healthy = recentChecks.stream().filter(check -> check.status() != MonitorStatus.DOWN).count();
        return healthy * 100.0 / recentChecks.size();
    }

    private double averageResponseTime(List<MonitorCheck> monitorChecks) {
        return monitorChecks.stream().mapToLong(MonitorCheck::responseTimeMillis).average().orElse(0);
    }

    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }
}
