package com.loadpulse.api.application.service;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class LoadTestMetricsTest {

    private SimpleMeterRegistry registry;
    private LoadTestMetrics metrics;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        metrics = new LoadTestMetrics(registry);
    }

    @Test
    void shouldRecordSuccessfulRequest() {
        metrics.recordSuccess(TimeUnit.MILLISECONDS.toNanos(10));

        assertEquals(1.0,
                registry.get("pulse.requests.success")
                        .counter().count());

        assertEquals(1,
                registry.get("pulse.requests.latency")
                        .timer().count());
    }

    @Test
    void shouldRecordFailedRequestByReason() {
        metrics.recordFailure(
                TimeUnit.MILLISECONDS.toNanos(15),
                "SERVER_ERROR"
        );

        assertEquals(1.0,
                registry.get("pulse.requests.failed")
                        .counter().count());

        assertEquals(1.0,
                registry.get("pulse.requests.failed.by.reason")
                        .tag("reason", "SERVER_ERROR")
                        .counter().count());

        assertEquals(1,
                registry.get("pulse.requests.latency")
                        .timer().count());
    }

    @Test
    void shouldTrackActiveTests() {
        metrics.testStarted();

        assertEquals(1.0,
                registry.get("pulse.tests.active")
                        .gauge().value());

        metrics.testFinished();

        assertEquals(0.0,
                registry.get("pulse.tests.active")
                        .gauge().value());
    }

    @Test
    void shouldRecordCompletedTest() {
        metrics.testCompleted();

        assertEquals(1.0,
                registry.get("pulse.tests.completed")
                        .counter().count());
    }

    @Test
    void shouldRecordFailedTest() {
        metrics.testFailed();

        assertEquals(1.0,
                registry.get("pulse.tests.failed")
                        .counter().count());
    }

    @Test
    void shouldAccumulateMultipleRequests() {
        metrics.recordSuccess(TimeUnit.MILLISECONDS.toNanos(5));
        metrics.recordSuccess(TimeUnit.MILLISECONDS.toNanos(10));

        metrics.recordFailure(
                TimeUnit.MILLISECONDS.toNanos(20),
                "TIMEOUT"
        );

        assertEquals(2.0,
                registry.get("pulse.requests.success")
                        .counter().count());

        assertEquals(1.0,
                registry.get("pulse.requests.failed")
                        .counter().count());

        assertEquals(3,
                registry.get("pulse.requests.latency")
                        .timer().count());
    }
}