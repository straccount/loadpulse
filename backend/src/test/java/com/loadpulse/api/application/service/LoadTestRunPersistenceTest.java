package com.loadpulse.api.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.loadpulse.api.domain.model.LoadTestConfig;
import com.loadpulse.api.domain.model.LoadTestRun;
import com.loadpulse.api.infrastructure.persistence.LoadTestRunJpaRepository;

class LoadTestRunPersistenceTest {

    @Mock
    private LoadTestRunJpaRepository repository;

    private LoadTestRunPersistence persistence;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);
        persistence = new LoadTestRunPersistence(repository);
    }

    @Test
    void devePermitirApenasUmaReivindicacao() {

        LoadTestConfig config = mock(LoadTestConfig.class);
        LoadTestRun run = new LoadTestRun(config);

        // Evita acesso a uma associação real do banco.
        when(config.getTargetApi()) .thenReturn(mock( com.loadpulse.api.domain.model.TargetApi.class ));
        when(repository.findByIdForUpdate(1L)) .thenReturn(Optional.of(run));

        Optional<LoadTestConfig> primeira = persistence.claim(1L);
        Optional<LoadTestConfig> segunda = persistence.claim(1L);

        assertTrue(primeira.isPresent());
        assertTrue(segunda.isEmpty());

        verify(repository, times(2)) .findByIdForUpdate(1L);
    }
}