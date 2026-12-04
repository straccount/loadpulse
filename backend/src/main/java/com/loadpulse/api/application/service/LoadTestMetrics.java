package com.loadpulse.api.application.service;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;

@Component
public class LoadTestMetrics {

    private final Counter successfulRequests;
    private final Counter failedRequests;
    private final Counter completedTests;
    private final Counter failedTests;
    private final Timer requestLatency;
    private final MeterRegistry meterRegistry;
    

    private final AtomicInteger activeTests = new AtomicInteger();

    public LoadTestMetrics(MeterRegistry registry) {
        this.meterRegistry = registry;

        successfulRequests = Counter.builder("pulse.requests.success")
                .description("Successful requests executed by Pulse")
                .register(registry);

        failedRequests = Counter.builder("pulse.requests.failed")
                .description("Failed requests executed by Pulse")
                .register(registry);

        completedTests = Counter.builder("pulse.tests.completed")
                .description("Successfully completed load tests")
                .register(registry);

        failedTests = Counter.builder("pulse.tests.failed")
                .description("Load tests that failed during execution")
                .register(registry);

        requestLatency = Timer.builder("pulse.requests.latency")
                .description("Latency of requests executed by Pulse")
                .publishPercentileHistogram()
                .register(registry);

        Gauge.builder("pulse.tests.active", activeTests, AtomicInteger::get)
                .description("Currently running load tests")
                .register(registry);
    }

    public void testStarted() {
        activeTests.incrementAndGet();
    }

    public void testCompleted() {
        completedTests.increment();
    }

    public void testFailed() {
        failedTests.increment();
    }

    public void testFinished() {
        activeTests.decrementAndGet();
    }

    public void recordSuccess(long latencyNanos) {
        successfulRequests.increment();
        requestLatency.record(latencyNanos, TimeUnit.NANOSECONDS);
    }

    public void recordFailure(long latencyNanos, String reason) {
        failedRequests.increment();
        requestLatency.record(latencyNanos, TimeUnit.NANOSECONDS);
        meterRegistry.counter("pulse.requests.failed.by.reason","reason", reason).increment();
    }
}