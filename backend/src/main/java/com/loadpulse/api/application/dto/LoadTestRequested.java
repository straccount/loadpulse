package com.loadpulse.api.application.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record LoadTestRequested(
        UUID eventId,
        Long runId,
        OffsetDateTime occurredAt
) {
}