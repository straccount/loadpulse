ALTER TABLE load_test_runs
ADD COLUMN avg_latency_ms DOUBLE PRECISION,
ADD COLUMN p50_latency_ms DOUBLE PRECISION,
ADD COLUMN p95_latency_ms DOUBLE PRECISION,
ADD COLUMN p99_latency_ms DOUBLE PRECISION,
ADD COLUMN throughput_rps DOUBLE PRECISION,
ADD COLUMN error_rate DOUBLE PRECISION,
ADD COLUMN execution_duration_ms BIGINT;

ALTER TABLE load_test_runs
ADD CONSTRAINT chk_performance_metrics
CHECK (
    (avg_latency_ms IS NULL OR avg_latency_ms >= 0)
    AND (p50_latency_ms IS NULL OR p50_latency_ms >= 0)
    AND (p95_latency_ms IS NULL OR p95_latency_ms >= 0)
    AND (p99_latency_ms IS NULL OR p99_latency_ms >= 0)
    AND (throughput_rps IS NULL OR throughput_rps >= 0)
    AND (error_rate IS NULL OR error_rate BETWEEN 0 AND 100)
    AND (execution_duration_ms IS NULL OR execution_duration_ms >= 0)
);