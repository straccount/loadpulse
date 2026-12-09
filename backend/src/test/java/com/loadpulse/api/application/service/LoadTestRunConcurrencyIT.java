package com.loadpulse.api.application.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.loadpulse.api.domain.model.LoadTestRun;
import com.loadpulse.api.domain.model.LoadTestStatus;
import com.loadpulse.api.infrastructure.persistence.LoadTestConfigJpaRepository;
import com.loadpulse.api.infrastructure.persistence.LoadTestRunJpaRepository;

@SpringBootTest
class LoadTestRunConcurrencyIT {

    @Autowired
    private LoadTestRunPersistence persistence;

    @Autowired
    private LoadTestRunJpaRepository runRepository;

    @Autowired
    private LoadTestConfigJpaRepository configRepository;

    @Test
    void apenasUmaThreadDeveReivindicarExecucao() throws Exception {

        var configs = configRepository.findAll();

        assertFalse(configs.isEmpty(),
            "Cadastre uma configuração de teste antes de executar este teste");

        var run = runRepository.saveAndFlush(
            new LoadTestRun(configs.getFirst())
        );

        Long runId = run.getId();

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            Callable<Boolean> task = () -> {
                ready.countDown();
                start.await();

                return persistence.claim(runId).isPresent();
            };

            Future<Boolean> first = executor.submit(task);
            Future<Boolean> second = executor.submit(task);

            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();

            boolean result1 = first.get(15, TimeUnit.SECONDS);
            boolean result2 = second.get(15, TimeUnit.SECONDS);

            assertNotEquals(result1, result2);

            assertEquals(
                LoadTestStatus.RUNNING,
                runRepository.findById(runId)
                    .orElseThrow()
                    .getStatus()
            );

        } finally {
            start.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS));
            runRepository.deleteById(runId);
        }
    }
}