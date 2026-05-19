package com.pulsewatch.controller;

import com.pulsewatch.dto.DashboardSummary;
import com.pulsewatch.dto.MonitorRequest;
import com.pulsewatch.dto.UptimeSummary;
import com.pulsewatch.model.Incident;
import com.pulsewatch.model.Monitor;
import com.pulsewatch.model.MonitorCheck;
import com.pulsewatch.service.MonitorService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@CrossOrigin(origins = "${pulsewatch.cors-origin:http://localhost:5173}")
@RestController
@RequestMapping("/api")
public class MonitorController {
    private final MonitorService monitorService;

    public MonitorController(MonitorService monitorService) {
        this.monitorService = monitorService;
    }

    @GetMapping("/dashboard/summary")
    public DashboardSummary dashboardSummary() {
        return monitorService.dashboardSummary();
    }

    @GetMapping("/monitors")
    public List<Monitor> listMonitors() {
        return monitorService.listMonitors();
    }

    @PostMapping("/monitors")
    public Monitor createMonitor(@Valid @RequestBody MonitorRequest request) {
        return monitorService.createMonitor(request);
    }

    @GetMapping("/monitors/{monitorId}")
    public Monitor getMonitor(@PathVariable UUID monitorId) {
        return monitorService.getMonitor(monitorId);
    }

    @PutMapping("/monitors/{monitorId}")
    public Monitor updateMonitor(@PathVariable UUID monitorId, @Valid @RequestBody MonitorRequest request) {
        return monitorService.updateMonitor(monitorId, request);
    }

    @DeleteMapping("/monitors/{monitorId}")
    public ResponseEntity<Void> deleteMonitor(@PathVariable UUID monitorId) {
        monitorService.deleteMonitor(monitorId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/monitors/{monitorId}/checks")
    public MonitorCheck runCheck(@PathVariable UUID monitorId) {
        return monitorService.runCheck(monitorId);
    }

    @GetMapping("/monitors/{monitorId}/checks")
    public List<MonitorCheck> listChecks(@PathVariable UUID monitorId) {
        return monitorService.listChecks(monitorId);
    }

    @GetMapping("/monitors/{monitorId}/incidents")
    public List<Incident> listIncidents(@PathVariable UUID monitorId) {
        return monitorService.listIncidents(monitorId);
    }

    @GetMapping("/monitors/{monitorId}/uptime-summary")
    public UptimeSummary uptimeSummary(@PathVariable UUID monitorId) {
        return monitorService.uptimeSummary(monitorId);
    }

    @GetMapping("/reports/monitor/{monitorId}/csv")
    public ResponseEntity<byte[]> exportCsv(@PathVariable UUID monitorId) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=pulsewatch-monitor-" + monitorId + ".csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(monitorService.exportCsv(monitorId));
    }

    @GetMapping("/reports/monitor/{monitorId}/pdf")
    public ResponseEntity<byte[]> exportPdf(@PathVariable UUID monitorId) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=pulsewatch-monitor-" + monitorId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(monitorService.exportPdf(monitorId));
    }
}
