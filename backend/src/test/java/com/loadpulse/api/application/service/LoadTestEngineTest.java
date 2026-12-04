package com.loadpulse.api.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.net.ConnectException;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.loadpulse.api.application.exception.LoadTestCancelledException;
import com.loadpulse.api.domain.model.LoadTestConfig;
import com.loadpulse.api.domain.model.TargetApi;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

class LoadTestEngineTest {

    private SimpleMeterRegistry registry;
    private LoadTestEngine engine;
    private LoadTestMetrics metrics;
    private HttpClient httpClient;

    @BeforeEach
    void setUp() {

        registry = new SimpleMeterRegistry();

        httpClient = mock(HttpClient.class);
        metrics = new LoadTestMetrics(registry);
        engine = new LoadTestEngine(new PerformanceMetricsCalculator(), metrics,
                new RequestFailureClassifier(), httpClient);
    }

    @Test
    void shouldSkipHttpWhenAlreadyCancelled() {
        var control = new LoadTestExecutionControl();
        control.cancel();

        assertThrows(LoadTestCancelledException.class, () -> engine.execute(createConfig(), control));

        verifyNoInteractions(httpClient);
        assertCancelledMetrics();
    }

    @Test
    void shouldInterruptHttpAndWaitForRequestToExit() throws Exception {
        var control = new LoadTestExecutionControl();
        var entered = new CountDownLatch(1);
        var interrupted = new CountDownLatch(1);
        var exit = new CountDownLatch(1);
        var config = createConfig();
        config.setVirtualUsers(1);
        config.setDurationSeconds(15);
        when(httpClient.send(any(), any(HttpResponse.BodyHandler.class))).thenAnswer(invocation -> {
            entered.countDown();
            try {
                assertTrue(exit.await(5, TimeUnit.SECONDS));
                throw new AssertionError("HTTP request was not interrupted");
            } catch (InterruptedException ex) {
                interrupted.countDown();
                assertTrue(exit.await(5, TimeUnit.SECONDS));
                throw ex;
            }
        });

        try (var caller = Executors.newVirtualThreadPerTaskExecutor()) {
            var result = caller.submit(() -> engine.execute(config, control));
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS));
                control.cancel();
                assertTrue(interrupted.await(5, TimeUnit.SECONDS));
                assertEquals(1, registry.get("pulse.tests.active").gauge().value());
            } finally {
                control.cancel();
                exit.countDown();
            }
            var failure = assertThrows(ExecutionException.class, () -> result.get(5, TimeUnit.SECONDS));
            assertInstanceOf(LoadTestCancelledException.class, failure.getCause());
        }

        assertCancelledMetrics();
        assertEquals(1, registry.get("pulse.requests.failed.by.reason").tag("reason", "INTERRUPTED").counter().count());
        assertEquals(1, registry.get("pulse.requests.latency").timer().count());
    }

    @Test
    void shouldRejectCompletionIfCancelledDuringResultCalculation() throws Exception {
        var control = new LoadTestExecutionControl();
        var calculating = new CountDownLatch(1);
        var finishCalculation = new CountDownLatch(1);
        var calculator = mock(PerformanceMetricsCalculator.class);
        when(calculator.calculate(any(), anyLong(), anyLong(), anyLong())).thenAnswer(invocation -> {
            calculating.countDown();
            assertTrue(finishCalculation.await(5, TimeUnit.SECONDS));
            return null;
        });
        var response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(httpClient.send(any(), any(HttpResponse.BodyHandler.class))).thenReturn(response);
        var testEngine = new LoadTestEngine(calculator, metrics, new RequestFailureClassifier(), httpClient);

        try (var caller = Executors.newVirtualThreadPerTaskExecutor()) {
            var result = caller.submit(() -> testEngine.execute(createConfig(), control));
            try {
                assertTrue(calculating.await(5, TimeUnit.SECONDS));
                control.cancel();
            } finally {
                finishCalculation.countDown();
            }
            var failure = assertThrows(ExecutionException.class, () -> result.get(5, TimeUnit.SECONDS));
            assertInstanceOf(LoadTestCancelledException.class, failure.getCause());
        }

        assertCancelledMetrics();
    }

    @Test
    void shouldStopHttpAndRestoreInterruptWhenSchedulerIsInterrupted() throws Exception {
        var entered = new CountDownLatch(1);
        var httpInterrupted = new CountDownLatch(1);
        var scheduler = new AtomicReference<Thread>();
        var config = createConfig();
        config.setVirtualUsers(1);
        config.setDurationSeconds(15);
        when(httpClient.send(any(), any(HttpResponse.BodyHandler.class))).thenAnswer(invocation -> {
            entered.countDown();
            try {
                new CountDownLatch(1).await(5, TimeUnit.SECONDS);
                throw new AssertionError("HTTP request was not interrupted");
            } catch (InterruptedException ex) {
                httpInterrupted.countDown();
                throw ex;
            }
        });

        try (var caller = Executors.newVirtualThreadPerTaskExecutor()) {
            var result = caller.submit(() -> {
                scheduler.set(Thread.currentThread());
                assertThrows(InterruptedException.class, () -> engine.execute(config));
                return Thread.currentThread().isInterrupted();
            });
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS));
            } finally {
                var thread = scheduler.get();
                if (thread != null) {
                    thread.interrupt();
                }
            }
            assertTrue(result.get(5, TimeUnit.SECONDS));
        }

        assertEquals(0, httpInterrupted.getCount());
        assertEquals(1, registry.get("pulse.tests.failed").counter().count());
        assertEquals(0, registry.get("pulse.tests.completed").counter().count());
        assertEquals(0, registry.get("pulse.tests.active").gauge().value());
    }

    private void assertCancelledMetrics() {
        assertEquals(0, registry.get("pulse.tests.completed").counter().count());
        assertEquals(0, registry.get("pulse.tests.failed").counter().count());
        assertEquals(0, registry.get("pulse.tests.active").gauge().value());
    }

    @Test
    void shouldRecordSuccessfulRequests() throws Exception {

        HttpResponse<Void> response = mock(HttpResponse.class);

        when(response.statusCode()).thenReturn(200);
        when(httpClient.send( any(), any(HttpResponse.BodyHandler.class) )).thenReturn(response);

        LoadTestConfig config = createConfig();

        var result = engine.execute(config);
        long total = result.totalRequests();

        assertEquals(total, result.successfulRequests());
        assertEquals(0, result.failedRequests());

        assertEquals( total, registry.get("pulse.requests.success") .counter().count() );
        assertEquals( total, registry.get("pulse.requests.latency") .timer().count() );
        assertEquals(1, registry.get("pulse.tests.completed").counter().count());
        assertEquals(0, registry.get("pulse.tests.active").gauge().value());
    }

    @Test
    void shouldClassifyServerErrors() throws Exception {

        HttpResponse<Void> response = mock(HttpResponse.class);

        when(response.statusCode()).thenReturn(503);
        when(httpClient.send(
                any(),
                any(HttpResponse.BodyHandler.class)
        )).thenReturn(response);

        var result = engine.execute(createConfig());

        assertEquals(0, result.successfulRequests());
        assertEquals(result.totalRequests(), result.failedRequests());
        assertEquals( result.failedRequests(), registry.get("pulse.requests.failed.by.reason") .tag("reason", "SERVER_ERROR") .counter().count() );
    }

    @Test
    void shouldClassifyConnectionErrors() throws Exception {

        when(httpClient.send( any(), any(HttpResponse.BodyHandler.class) )).thenThrow(new ConnectException("Connection refused"));

        var result = engine.execute(createConfig());

        assertEquals(0, result.successfulRequests());
        assertEquals(result.totalRequests(), result.failedRequests());
        assertEquals( result.failedRequests(), registry.get("pulse.requests.failed.by.reason") .tag("reason", "CONNECTION_ERROR") .counter().count() );
    }

    @Test
    void shouldClassifyHttpTimeout() throws Exception {
    
        when(httpClient.send(
                any(),
                any(HttpResponse.BodyHandler.class)
        )).thenThrow(new HttpTimeoutException("Request timed out"));
    
        var result = engine.execute(createConfig());
    
        assertEquals(0, result.successfulRequests());
        assertEquals(result.totalRequests(), result.failedRequests());
        assertTrue(result.totalRequests() > 0);
    
        assertEquals( result.failedRequests(), registry.get("pulse.requests.failed.by.reason") .tag("reason", "TIMEOUT") .counter().count() );
    
        assertEquals( result.totalRequests(), registry.get("pulse.requests.latency") .timer().count() );
    }

    @Test
    void shouldClassifyInterruptedRequest() throws Exception {

        when(httpClient.send( any(), any(HttpResponse.BodyHandler.class) )).thenThrow(new InterruptedException("Request interrupted"));

        var result = engine.execute(createConfig());

        assertEquals(0, result.successfulRequests());
        assertEquals(result.totalRequests(), result.failedRequests());
        assertTrue(result.totalRequests() > 0);
        assertEquals( result.failedRequests(), registry.get("pulse.requests.failed.by.reason") .tag("reason", "INTERRUPTED") .counter().count() );
        assertEquals( 0.0, registry.get("pulse.tests.active") .gauge().value() );
    }

       @Test
    public void shouldMaintainMetricsConsistency() throws Exception {


        HttpResponse<Void> successResponse = mock(HttpResponse.class);
        HttpResponse<Void> failureResponse = mock(HttpResponse.class);

        when(successResponse.statusCode()).thenReturn(200);
        when(failureResponse.statusCode()).thenReturn(503);

        var calls = new AtomicInteger();
        when(httpClient.send(
                        any(),
                        any(HttpResponse.BodyHandler.class))).thenAnswer(invocation -> {
                                if (calls.getAndIncrement() % 2 == 0) {
                                        return successResponse; 
                                }
                        return failureResponse;
                        });

        var result = engine.execute(createConfig());

        long successful = result.successfulRequests();
        long failed = result.failedRequests();
        long total = result.totalRequests();

        assertTrue(total > 0);
        assertEquals(total, successful + failed);
        assertEquals( successful, registry.get("pulse.requests.success") .counter().count());
        assertEquals( failed, registry.get("pulse.requests.failed") .counter().count());
        assertEquals( total, registry.get("pulse.requests.latency") .timer().count());
        assertEquals( 0.0, registry.get("pulse.tests.active") .gauge().value());
    }
    
    private LoadTestConfig createConfig() {

        TargetApi target = new TargetApi();
        target.setBaseUrl("http://127.0.0.1:8080/api/v1/demo/ping");
        LoadTestConfig config = new LoadTestConfig();

        config.setTargetApi(target);
        config.setVirtualUsers(5);
        config.setRequestsPerSecond(10);
        config.setDurationSeconds(1);
        config.setTimeoutMs(3000);

        return config;
    }
}
