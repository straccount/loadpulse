package com.loadpulse.api.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.ConnectException;
import java.net.http.HttpTimeoutException;

import org.junit.jupiter.api.Test;

class RequestFailureClassifierTest {

    private final RequestFailureClassifier classifier = new RequestFailureClassifier();

    @Test
    void shouldClassifyRateLimit() {
        assertEquals("RATE_LIMIT",classifier.classify(429)
        );
    }

    @Test
    void shouldClassifyServerError() {
        assertEquals("SERVER_ERROR",classifier.classify(503)
        );
    }

    @Test
    void shouldClassifyClientError() {
        assertEquals("CLIENT_ERROR",classifier.classify(404));
    }

    @Test
    void shouldClassifyTimeout() {
        assertEquals("TIMEOUT", classifier.classify(new HttpTimeoutException("Request timed out")));
    }

    @Test
    void shouldClassifyConnectionError() {
        assertEquals("CONNECTION_ERROR",classifier.classify(new ConnectException("Connection refused")));
    }
}