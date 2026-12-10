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

            if (event == null
                    || !"LOAD_TEST_REQUESTED".equals(
                            event.path("eventType").asText())
                    || !event.path("runId").isIntegralNumber()
                    || !event.path("runId").canConvertToLong()
                    || event.path("runId").longValue() <= 0) {
                throw new IllegalArgumentException( "Invalid load test event" );
            }

            runId = event.path("runId").longValue();
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException( "Malformed Kafka event", e );
        }

        try {
            var config = persistence.claim(runId);
            if (config.isEmpty()) {
                log.info( "Duplicate execution ignored: runId={}", runId );
                return;
            }

            worker.execute(runId, config.get());
        } catch (LoadTestRunNotFoundException e) {
            throw new IllegalArgumentException( "Unknown load test run: " + runId, e );
        }
    }
}