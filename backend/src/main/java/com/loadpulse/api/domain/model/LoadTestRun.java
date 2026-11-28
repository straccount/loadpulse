package com.loadpulse.api.domain.model;

import java.time.OffsetDateTime;

import jakarta.persistence.*;

@Entity
@Table(name = "load_test_runs")
public class LoadTestRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "load_test_config_id", nullable = false)
    private LoadTestConfig config;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LoadTestStatus status;

    @Column(name = "started_at")
    private OffsetDateTime startedAt;

    @Column(name = "finished_at")
    private OffsetDateTime finishedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "total_requests", nullable = false)
    private Long totalRequests = 0L;

    @Column(name = "successful_requests", nullable = false)
    private Long successfulRequests = 0L;

    @Column(name = "failed_requests", nullable = false)
    private Long failedRequests = 0L;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "avg_latency_ms")
    private Double avgLatencyMs;

    @Column(name = "p50_latency_ms")
    private Double p50LatencyMs;

    @Column(name = "p95_latency_ms")
    private Double p95LatencyMs;

    @Column(name = "p99_latency_ms")
    private Double p99LatencyMs;

    @Column(name = "throughput_rps")
    private Double throughputRps;

    @Column(name = "error_rate")
    private Double errorRate;

    @Column(name = "execution_duration_ms")
    private Long executionDurationMs;

    protected LoadTestRun() {
    }

    public LoadTestRun(LoadTestConfig config) {
        this.config = config;
        this.status = LoadTestStatus.PENDING;
        this.createdAt = OffsetDateTime.now();
    }

    public void start() {

        if (status != LoadTestStatus.PENDING) {
            throw new IllegalStateException(
                "Only pending tests can be started"
            );
        }

        this.status = LoadTestStatus.RUNNING;
        this.startedAt = OffsetDateTime.now();
    }

    public void complete() {

        if (status != LoadTestStatus.RUNNING) {
            throw new IllegalStateException(
                "Only running tests can be completed"
            );
        }

        this.status = LoadTestStatus.COMPLETED;
        this.finishedAt = OffsetDateTime.now();
    }

    public void fail(String message) {

        if (status != LoadTestStatus.RUNNING) {
            throw new IllegalStateException(
                "Only running tests can fail"
            );
        }

        this.status = LoadTestStatus.FAILED;
        this.finishedAt = OffsetDateTime.now();
        this.errorMessage = message;
    }

    public Long getId() {
        return id;
    }

    public LoadTestConfig getConfig() {
        return config;
    }

    public LoadTestStatus getStatus() {
        return status;
    }

    public OffsetDateTime getStartedAt() {
        return startedAt;
    }

    public OffsetDateTime getFinishedAt() {
        return finishedAt;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Long getTotalRequests() {
        return totalRequests;
    }

    public Long getSuccessfulRequests() {
        return successfulRequests;
    }

    public Long getFailedRequests() {
        return failedRequests;
    }

    public Double getAvgLatencyMs() {
    return avgLatencyMs;
    }

    public Double getP50LatencyMs() {
        return p50LatencyMs;
    }

    public Double getP95LatencyMs() {
        return p95LatencyMs;
    }

    public Double getP99LatencyMs() {
        return p99LatencyMs;
    }

    public Double getThroughputRps() {
        return throughputRps;
    }

    public Double getErrorRate() {
        return errorRate;
    }

    public Long getExecutionDurationMs() {
        return executionDurationMs;
    }

    public void setResults(
        long totalRequests,
        long successfulRequests,
        long failedRequests) {

    if (totalRequests < 0
            || successfulRequests < 0
            || failedRequests < 0
            || totalRequests != successfulRequests + failedRequests) {

        throw new IllegalArgumentException(
                "Invalid load test metrics"
        );
    }

    this.totalRequests = totalRequests;
    this.successfulRequests = successfulRequests;
    this.failedRequests = failedRequests;
    }

    public void setPerformanceMetrics(
        double avgLatencyMs,
        double p50LatencyMs,
        double p95LatencyMs,
        double p99LatencyMs,
        double throughputRps,
        double errorRate,
        long executionDurationMs) {

    if (avgLatencyMs < 0 ||
        p50LatencyMs < 0 ||
        p95LatencyMs < 0 ||
        p99LatencyMs < 0 ||
        throughputRps < 0 ||
        errorRate < 0 ||
        errorRate > 100 ||
        executionDurationMs < 0) {

        throw new IllegalArgumentException(
            "Invalid performance metrics"
        );
    }

    this.avgLatencyMs = avgLatencyMs;
    this.p50LatencyMs = p50LatencyMs;
    this.p95LatencyMs = p95LatencyMs;
    this.p99LatencyMs = p99LatencyMs;
    this.throughputRps = throughputRps;
    this.errorRate = errorRate;
    this.executionDurationMs = executionDurationMs;
    }   
}