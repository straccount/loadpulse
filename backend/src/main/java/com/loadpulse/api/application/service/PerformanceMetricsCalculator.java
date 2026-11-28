package com.loadpulse.api.application.service;

import java.util.List;

import org.springframework.stereotype.Component;

import com.loadpulse.api.application.dto.PerformanceMetrics;

@Component
public class PerformanceMetricsCalculator {

    public PerformanceMetrics calculate(List<Long> latenciesNanos, long successfulRequests, long failedRequests, long executionDurationNanos) {

        long totalRequests = successfulRequests + failedRequests;
        List<Long> sorted = latenciesNanos.stream().sorted().toList();
        double average = sorted.stream().mapToDouble(Long::doubleValue).average().orElse(0.0) / 1_000_000.0;

        double p50 = percentile(sorted, 50);
        double p95 = percentile(sorted, 95);
        double p99 = percentile(sorted, 99);

        double durationSeconds = executionDurationNanos / 1_000_000_000.0;
        double throughput = durationSeconds > 0 ? totalRequests / durationSeconds : 0.0;

        double errorRate = totalRequests > 0 ? (failedRequests * 100.0) / totalRequests : 0.0;

        return new PerformanceMetrics(average,p50,p95,p99,throughput,errorRate,executionDurationNanos / 1_000_000L);
    }

    private double percentile(List<Long> sorted, int percentile) {

        if (sorted.isEmpty()) {
            return 0.0;
        }

        int index = (int) Math.ceil(percentile / 100.0 * sorted.size()) - 1;
        
        return sorted.get(index) / 1_000_000.0;
    }

}