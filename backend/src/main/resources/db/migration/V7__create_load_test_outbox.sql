CREATE TABLE load_test_outbox (
    event_id UUID PRIMARY KEY,
    run_id BIGINT NOT NULL UNIQUE REFERENCES load_test_runs(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ
);

CREATE INDEX idx_load_test_outbox_unpublished
    ON load_test_outbox (created_at, event_id)
    WHERE published_at IS NULL;
