package com.loadpulse.api.application.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.loadpulse.api.application.dto.LoadTestResult;
import com.loadpulse.api.domain.model.LoadTestConfig;

@Service
public class LoadTestWorker {

    private static final Logger log = LoggerFactory.getLogger(LoadTestWorker.class);

    private final LoadTestEngine engine;
    private final LoadTestRunPersistence persistence;

    public LoadTestWorker( LoadTestEngine engine, LoadTestRunPersistence persistence) {
        this.engine = engine;
        this.persistence = persistence;
    }

    public void execute(Long runId, LoadTestConfig config) {
        try {
            LoadTestResult result = engine.execute(config);
            persistence.complete(runId, result);
            log.info("Load test completed: runId={}", runId);
        } catch (Exception e) {
            log.error("Load test failed: runId={}", runId, e);
            persistence.fail(runId, e.getMessage());
        }
    }
}