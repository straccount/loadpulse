package com.loadpulse.api.infrastructure.persistence;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.loadpulse.api.domain.model.LoadTestRun;

public interface LoadTestRunJpaRepository extends JpaRepository<LoadTestRun, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select run from LoadTestRun run where run.id = :id")
    Optional<LoadTestRun> findByIdForUpdate(@Param("id") Long id);
}
