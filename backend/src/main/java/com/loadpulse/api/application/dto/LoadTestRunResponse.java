package com.loadpulse.api.application.dto;

import java.time.OffsetDateTime;

import com.loadpulse.api.domain.model.LoadTestRun;
import com.loadpulse.api.domain.model.LoadTestStatus;

public record LoadTestRunResponse(

    Long id,
    Long loadTestConfigId,
    LoadTestStatus status,

    OffsetDateTime createdAt,
    OffsetDateTime startedAt,
    OffsetDateTime finishedAt,

    String errorMessage,

    Long totalRequests,
    Long successfulRequests,
    Long failedRequests,

    Double avgLatencyMs,
    Double p50LatencyMs,
    Double p95LatencyMs,
    Double p99LatencyMs,

    Double throughputRps,
    Double errorRate,
    Long executionDurationMs

) {

    public static LoadTestRunResponse from(LoadTestRun run) {

        return new LoadTestRunResponse(
            run.getId(),
            run.getConfig().getId(),
            run.getStatus(),

            run.getCreatedAt(),
            run.getStartedAt(),
            run.getFinishedAt(),

            run.getErrorMessage(),

            run.getTotalRequests(),
            run.getSuccessfulRequests(),
            run.getFailedRequests(),

            run.getAvgLatencyMs(),
            run.getP50LatencyMs(),
            run.getP95LatencyMs(),
            run.getP99LatencyMs(),

            run.getThroughputRps(),
            run.getErrorRate(),
            run.getExecutionDurationMs()
        );
    }
}