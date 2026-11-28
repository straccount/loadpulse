package com.loadpulse.api.application.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

class PerformanceMetricsCalculatorTest {

    private final PerformanceMetricsCalculator calculator = new PerformanceMetricsCalculator();

    @Test
    void shouldCalculatePerformanceMetrics() {

        List<Long> latencies = List.of(
                10_000_000L,
                20_000_000L,
                30_000_000L,
                40_000_000L,
                100_000_000L
        );

        var result = calculator.calculate(
                latencies,
                4,
                1,
                1_000_000_000L
        );

        assertEquals(40.0, result.avgLatencyMs(), 0.001);
        assertEquals(30.0, result.p50LatencyMs(), 0.001);
        assertEquals(100.0, result.p95LatencyMs(), 0.001);
        assertEquals(100.0, result.p99LatencyMs(), 0.001);
        assertEquals(5.0, result.throughputRps(), 0.001);
        assertEquals(20.0, result.errorRate(), 0.001);
        assertEquals(1000L, result.executionDurationMs());
    }

    @Test
    void shouldHandleEmptyResults() {

        var result = calculator.calculate(
                List.of(),
                0,
                0,
                1_000_000_000L
        );

        assertEquals(0.0, result.avgLatencyMs());
        assertEquals(0.0, result.throughputRps());
        assertEquals(0.0, result.errorRate());
    }
}
