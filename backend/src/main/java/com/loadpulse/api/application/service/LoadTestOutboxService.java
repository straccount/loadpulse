package com.loadpulse.api.application.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.loadpulse.api.infrastructure.persistence.LoadTestOutbox;
import com.loadpulse.api.infrastructure.persistence.LoadTestOutboxJpaRepository;

@Service
public class LoadTestOutboxService {

    private final LoadTestOutboxJpaRepository repository;

    public LoadTestOutboxService(LoadTestOutboxJpaRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void register(Long runId) {
        repository.save(new LoadTestOutbox(runId));
    }

    @Transactional(readOnly = true)
    public List<LoadTestOutbox> findPending() {
        return repository .findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();
    }

    @Transactional
    public void markPublished(UUID eventId) {
        LoadTestOutbox event = repository.findById(eventId) .orElseThrow(() -> new IllegalArgumentException( "Outbox event not found: " + eventId ));
        event.markPublished();
    }
}