package com.loadpulse.api.infrastructure.kafka;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;
import tools.jackson.core.JacksonException;


@Component
public class LoadTestRequestProducer {

    private static final String TOPIC = "pulse.loadtest.requested";

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper objectMapper;

    public LoadTestRequestProducer(
            KafkaTemplate<String, String> kafkaTemplate,
            JsonMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public CompletableFuture<SendResult<String, String>> publish(Long runId) {

        String message;

        try {
            message = objectMapper.writeValueAsString(
                Map.of(
                    "eventType", "LOAD_TEST_REQUESTED",
                    "runId", runId
                )
            );
        } catch (JacksonException e) {
            throw new IllegalStateException(
                "Erro ao serializar evento de teste de carga", e
            );
        }

        return kafkaTemplate.send(TOPIC, runId.toString(), message);
    }
}