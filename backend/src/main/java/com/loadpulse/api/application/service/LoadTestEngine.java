package com.loadpulse.api.application.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Service;

import com.loadpulse.api.application.dto.LoadTestResult;
import com.loadpulse.api.application.exception.LoadTestCancelledException;
import com.loadpulse.api.domain.model.LoadTestConfig;

@Service
public class LoadTestEngine {

    private static final String ALLOWED_TARGET = "http://127.0.0.1:8080/api/v1/demo/ping";
    private final PerformanceMetricsCalculator metricsCalculator;
    private final LoadTestMetrics loadTestMetrics;
    private final RequestFailureClassifier failureClassifier;

    public LoadTestEngine(
            PerformanceMetricsCalculator metricsCalculator,
            LoadTestMetrics loadTestMetrics,
            RequestFailureClassifier failureClassifier,
            HttpClient httpClient) {
        this.metricsCalculator = metricsCalculator;
        this.loadTestMetrics = loadTestMetrics;
        this.failureClassifier = failureClassifier;
        this.httpClient = httpClient;
    }

    private final HttpClient httpClient;

    public LoadTestResult execute(LoadTestConfig config) throws InterruptedException {
        return execute(config, new LoadTestExecutionControl());
    }

    public LoadTestResult execute(LoadTestConfig config, LoadTestExecutionControl control) throws InterruptedException {
        loadTestMetrics.testStarted();
        try {
            control.token().throwIfCancelled();
            String targetUrl = config.getTargetApi().getBaseUrl();
            if (!ALLOWED_TARGET.equals(targetUrl)) {
                throw new IllegalArgumentException("Target is not authorized for load testing");
            }

            if (config.getVirtualUsers() > 10
                    || config.getRequestsPerSecond() > 20
                    || config.getDurationSeconds() > 15) {
                throw new IllegalArgumentException("Local demo limits: 10 users, 20 RPS, 15 seconds");
            }

            AtomicLong successful = new AtomicLong();
            AtomicLong failed = new AtomicLong();
            List<Long> latencies = Collections.synchronizedList(new ArrayList<>());
            Semaphore concurrencyLimiter = new Semaphore(config.getVirtualUsers());
            HttpRequest request = HttpRequest.newBuilder(URI.create(targetUrl))
                    .timeout(Duration.ofMillis(config.getTimeoutMs()))
                    .GET()
                    .build();

            long intervalNanos = TimeUnit.SECONDS.toNanos(1) / config.getRequestsPerSecond();
            long executionStart = System.nanoTime();
            long deadline = executionStart + TimeUnit.SECONDS.toNanos(config.getDurationSeconds());
            long shutdownBudget = request.timeout().orElseThrow().plusSeconds(1).toNanos();
            long nextRequest = executionStart;

            var executor = Executors.newVirtualThreadPerTaskExecutor();
            try {
                while (System.nanoTime() < deadline) {
                    long remaining = nextRequest - System.nanoTime();
                    if (remaining > 0) {
                        control.token().awaitCancellation(remaining);
                    }
                    control.token().throwIfCancelled();
                    if (Thread.interrupted()) {
                        throw new InterruptedException();
                    }
                    if (System.nanoTime() >= deadline) {
                        break;
                    }
                    nextRequest += intervalNanos;
                    if (concurrencyLimiter.tryAcquire()) {
                        control.submit(executor, concurrencyLimiter,
                                () -> sendRequest(request, successful, failed, latencies));
                    }
                }
                executor.shutdown();
                if (!executor.awaitTermination(shutdownBudget, TimeUnit.NANOSECONDS)) {
                    throw new IllegalStateException("Load test executor exceeded its shutdown budget");
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw ex;
            } finally {
                if (!executor.isTerminated()) {
                    control.cancelTasks();
                    executor.shutdown();
                    awaitInterruptedTasks(executor, shutdownBudget);
                }
            }

            long executionDuration = System.nanoTime() - executionStart;
            long successCount = successful.get();
            long failureCount = failed.get();
            var metrics = metricsCalculator.calculate(latencies, successCount, failureCount, executionDuration);

            control.token().complete();
            loadTestMetrics.testCompleted();
            return new LoadTestResult(successCount + failureCount, successCount, failureCount, metrics);
        } catch (LoadTestCancelledException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            loadTestMetrics.testFailed();
            throw ex;
        } catch (Exception ex) {
            loadTestMetrics.testFailed();
            throw ex;
        } finally {
            loadTestMetrics.testFinished();
        }
    }

    private void sendRequest(HttpRequest request, AtomicLong successful, AtomicLong failed, List<Long> latencies) {
        long requestStart = System.nanoTime();
        String failure = null;
        try {
            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                failure = failureClassifier.classify(response.statusCode());
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            failure = "INTERRUPTED";
        } catch (Exception ex) {
            failure = failureClassifier.classify(ex);
        }

        long latency = System.nanoTime() - requestStart;
        latencies.add(latency);
        if (failure == null) {
            successful.incrementAndGet();
            loadTestMetrics.recordSuccess(latency);
        } else {
            failed.incrementAndGet();
            loadTestMetrics.recordFailure(latency, failure);
        }
    }

    private void awaitInterruptedTasks(ExecutorService executor, long budgetNanos) {
        long deadline = System.nanoTime() + budgetNanos;
        boolean interrupted = false;
        try {
            while (!executor.isTerminated()) {
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) {
                    throw new IllegalStateException("Load test executor did not terminate after interruption");
                }
                try {
                    executor.awaitTermination(remaining, TimeUnit.NANOSECONDS);
                } catch (InterruptedException ex) {
                    interrupted = true;
                }
            }
        } finally {
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
