package com.loadpulse.api.infrastructure.kafka;

import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.loadpulse.api.application.service.LoadTestOutboxService;

@Component
public class LoadTestOutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoadTestOutboxPublisher.class);

    private final LoadTestOutboxService outboxService;
    private final LoadTestRequestProducer producer;

    public LoadTestOutboxPublisher( LoadTestOutboxService outboxService, LoadTestRequestProducer producer) {
        this.outboxService = outboxService;
        this.producer = producer;
    }

    @Scheduled(fixedDelay = 5000)
    public void publishPending() {

        var pendingEvents = outboxService.findPending();
        for (var event : pendingEvents) {
            try {
                var result = producer.publish(event.getRunId()) .get(10, TimeUnit.SECONDS);
                outboxService.markPublished(event.getEventId());
                log.info(
                    "Outbox published: eventId={}, runId={}, offset={}",
                    event.getEventId(),
                    event.getRunId(),
                    result.getRecordMetadata().offset()
                );

            } catch (Exception e) {
                log.error( "Outbox publication failed: eventId={}, runId={}", event.getEventId(), event.getRunId(), e );
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }
}