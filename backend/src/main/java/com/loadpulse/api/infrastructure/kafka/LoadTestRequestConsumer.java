package com.loadpulse.api.infrastructure.kafka;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.loadpulse.api.application.exception.LoadTestRunNotFoundException;
import com.loadpulse.api.application.service.LoadTestRunPersistence;
import com.loadpulse.api.application.service.LoadTestWorker;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class LoadTestRequestConsumer {

    private static final Logger log = LoggerFactory.getLogger(LoadTestRequestConsumer.class);

    private final LoadTestRunPersistence persistence;
    private final LoadTestWorker worker;
    private final JsonMapper jsonMapper;

    public LoadTestRequestConsumer( LoadTestRunPersistence persistence, LoadTestWorker worker, JsonMapper jsonMapper) {
        this.persistence = persistence;
        this.worker = worker;
        this.jsonMapper = jsonMapper;
    }

    @KafkaListener( topics = "pulse.loadtest.requested", groupId = "pulse-loadtest-worker" )
    public void consume(ConsumerRecord<String, String> record) {

        Long runId;

        try {
            JsonNode event = jsonMapper.readTree(record.value());

            JsonNode eventType = event.path("eventType");
            JsonNode runIdNode = event.path("runId");

            if (!"LOAD_TEST_REQUESTED".equals(eventType.asText()) || !runIdNode.isIntegralNumber() || !runIdNode.canConvertToLong() || runIdNode.longValue() <= 0) {
                log.warn( "Invalid Kafka event: offset={}, payload={}", record.offset(), record.value() );
                return;
            }

            runId = runIdNode.longValue();

        } catch (Exception e) {
            log.warn("Malformed Kafka event: offset={}", record.offset(), e);
            return;
        }

        try {
            var config = persistence.claim(runId);
            if (config.isEmpty()) {
                log.info( "Duplicate or already started execution ignored: runId={}", runId );
                return;
            }
            log.info("Starting load test from Kafka: runId={}", runId);
            worker.execute(runId, config.get());

        } catch (LoadTestRunNotFoundException e) {
            log.warn("Unknown load test run: runId={}", runId);
        }
    }
}