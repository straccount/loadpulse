package com.loadpulse.api.application.dto;

    public record PerformanceMetrics(
            double avgLatencyMs,
            double p50LatencyMs,
            double p95LatencyMs,
            double p99LatencyMs,
            double throughputRps,
            double errorRate,
            long executionDurationMs
    ) {}
