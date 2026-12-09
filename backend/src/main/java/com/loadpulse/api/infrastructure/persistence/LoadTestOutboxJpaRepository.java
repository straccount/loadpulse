package com.loadpulse.api.infrastructure.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LoadTestOutboxJpaRepository extends JpaRepository<LoadTestOutbox, UUID> {
    @Query("SELECT l FROM LoadTestOutbox l WHERE l.publishedAt IS NULL ORDER BY l.createdAt asc")
    List<LoadTestOutbox> findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();
}