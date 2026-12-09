package com.loadpulse.api.infrastructure.kafka;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class LoadTestRequestProducerIT {

    @Autowired
    private LoadTestRequestProducer producer;

    @Test
    void devePublicarEventoNoKafka() throws Exception {

        Long runId = 100L;

        var result = producer.publish(runId)
                .get(10, TimeUnit.SECONDS);

        System.out.println(
            "Evento publicado no tópico: "
            + result.getRecordMetadata().topic()
        );

        System.out.println(
            "Offset: "
            + result.getRecordMetadata().offset()
        );
    }
}