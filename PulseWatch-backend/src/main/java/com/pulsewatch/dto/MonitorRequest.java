package com.pulsewatch.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record MonitorRequest(
        @NotBlank String name,
        @NotBlank @Pattern(regexp = "https?://.+", message = "URL must start with http:// or https://") String url,
        @Min(100) int expectedStatusCode,
        @Min(500) long timeoutMillis,
        @Min(15) long checkIntervalSeconds,
        String expectedKeyword,
        boolean sslCheckEnabled
) {
}
