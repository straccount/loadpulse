package com.loadpulse.api.infrastructure.persistence;

import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "load_test_outbox")
public class LoadTestOutbox {

    @Id
    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(name = "run_id", nullable = false)
    private Long runId;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "published_at")
    private OffsetDateTime publishedAt;

    protected LoadTestOutbox() {
    }

    public LoadTestOutbox(Long runId) {
        this.eventId = UUID.randomUUID();
        this.runId = runId;
        this.createdAt = OffsetDateTime.now();
    }

    public void markPublished() {
        if (this.publishedAt == null) {
            this.publishedAt = OffsetDateTime.now();
        }
    }

    public UUID getEventId() {
        return eventId;
    }

    public Long getRunId() {
        return runId;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getPublishedAt() {
        return publishedAt;
    }
}