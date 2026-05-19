package com.pulsewatch.service;

import com.pulsewatch.dto.MonitorRequest;
import com.pulsewatch.model.Monitor;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class MonitorServiceTest {
    @Test
    void exportCsvIncludesMonitorMetadataHeader() {
        MonitorService service = new MonitorService();
        Monitor monitor = service.createMonitor(new MonitorRequest(
                "Local API", "https://example.com", 200, 1000, 30, "Example", true));

        String csv = new String(service.exportCsv(monitor.id()), StandardCharsets.UTF_8);

        assertThat(csv).startsWith("monitor_name,url,checked_at,status,failure_type,http_status,response_time_ms,message");
    }

    @Test
    void exportPdfCreatesPdfBytes() {
        MonitorService service = new MonitorService();
        Monitor monitor = service.createMonitor(new MonitorRequest(
                "PDF Target", "https://example.com", 200, 1000, 30, "Example", true));

        byte[] pdf = service.exportPdf(monitor.id());

        assertThat(pdf).isNotEmpty();
        assertThat(new String(pdf, 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
    }
}
