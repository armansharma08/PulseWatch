package com.pulsewatch.model;

import java.time.Instant;
import java.util.UUID;

public record UserAccount(
        UUID id,
        String fullName,
        String email,
        String passwordHash,
        Instant createdAt
) {
}
