package com.loadpulse.api.infrastructure.kafka;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.loadpulse.api.application.service.LoadTestRunPersistence;
import com.loadpulse.api.application.service.LoadTestWorker;
import com.loadpulse.api.domain.model.LoadTestConfig;

import tools.jackson.databind.json.JsonMapper;

class LoadTestRequestConsumerTest {

    private LoadTestRunPersistence persistence;
    private LoadTestWorker worker;
    private LoadTestRequestConsumer consumer;

    @BeforeEach
    void setUp() {
        persistence = mock(LoadTestRunPersistence.class);
        worker = mock(LoadTestWorker.class);

        consumer = new LoadTestRequestConsumer( persistence, worker, JsonMapper.builder().build() );
    }

    private ConsumerRecord<String, String> record(String payload) {
        return new ConsumerRecord<>( "pulse.loadtest.requested", 0, 0L, "test", payload );
    }

    @Test
    void deveRejeitarMensagemInvalida() {
        assertThrows( IllegalArgumentException.class, () -> consumer.consume(record("{json invalido")) );

        verifyNoInteractions(persistence, worker);
    }

    @Test
    void deveIgnorarExecucaoDuplicada() {
        when(persistence.claim(18L)) .thenReturn(Optional.empty());

        consumer.consume(record( "{\"eventType\":\"LOAD_TEST_REQUESTED\",\"runId\":18}" ));

        verify(persistence).claim(18L);
        verifyNoInteractions(worker);
    }

    @Test
    void deveExecutarEventoValido() {
        LoadTestConfig config = mock(LoadTestConfig.class);

        when(persistence.claim(20L)) .thenReturn(Optional.of(config));
        consumer.consume(record( "{\"eventType\":\"LOAD_TEST_REQUESTED\",\"runId\":20}" ));

        verify(persistence).claim(20L);
        verify(worker).execute(20L, config);
    }

    @Test
    void devePropagarFalhaDeInfraestrutura() {
        when(persistence.claim(21L)) .thenThrow(new IllegalStateException("Database unavailable"));

        assertThrows( IllegalStateException.class, () -> consumer.consume(record( "{\"eventType\":\"LOAD_TEST_REQUESTED\",\"runId\":21}" )) );

        verifyNoInteractions(worker);
    }
}