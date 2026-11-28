package com.loadpulse.api.application.dto;

public record LoadTestResult(
    long totalRequests,
    long successfulRequests,
    long failedRequests,
    PerformanceMetrics metrics) 
    {}
