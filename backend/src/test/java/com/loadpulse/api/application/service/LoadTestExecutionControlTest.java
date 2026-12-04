package com.loadpulse.api.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.loadpulse.api.application.exception.LoadTestCancelledException;

class LoadTestExecutionControlTest {

    @Test
    void shouldReturnPermitWithoutSubmittingAfterCancellation() {
        var control = new LoadTestExecutionControl();
        var limiter = new Semaphore(0); // The scheduler already acquired its permit.
        Executor executor = mock(Executor.class);
        Runnable request = mock(Runnable.class);

        control.cancel();
        control.submit(executor, limiter, request);

        assertEquals(1, limiter.availablePermits());
        verifyNoInteractions(executor, request);
    }

    @Test
    void shouldReturnPermitOnceWhenQueuedTaskIsCancelled() {
        var control = new LoadTestExecutionControl();
        var limiter = new Semaphore(0);
        var queued = new AtomicReference<Runnable>();
        Runnable request = mock(Runnable.class);

        control.submit(queued::set, limiter, request);
        assertEquals(0, limiter.availablePermits());
        control.cancel();
        assertEquals(1, limiter.availablePermits());
        queued.get().run();
        control.cancel();

        assertEquals(1, limiter.availablePermits());
        verifyNoInteractions(request);
    }

    @Test
    void shouldReturnPermitOnRejectedSubmission() {
        var control = new LoadTestExecutionControl();
        var limiter = new Semaphore(0);
        Runnable request = mock(Runnable.class);

        assertThrows(RejectedExecutionException.class, () -> control.submit(task -> {
            throw new RejectedExecutionException();
        }, limiter, request));

        assertEquals(1, limiter.availablePermits());
        verifyNoInteractions(request);
    }

    @Test
    void shouldUnregisterTaskThatFinishesBeforeSubmissionReturns() {
        var control = spy(new LoadTestExecutionControl());
        var limiter = new Semaphore(0);
        Runnable request = mock(Runnable.class);
        var finished = new AtomicReference<Future<?>>();

        control.submit(task -> {
            task.run();
            finished.set((Future<?>) task);
        }, limiter, request);
        verify(control).unregister(finished.get());
        assertTrue(finished.get().isDone());
        assertEquals(1, limiter.availablePermits());
        control.cancel();
        assertFalse(finished.get().isCancelled());
        verify(request).run();
    }

    @Test
    void shouldHoldPermitUntilInterruptedTaskExits() throws Exception {
        var control = new LoadTestExecutionControl();
        var limiter = new Semaphore(0);
        var entered = new CountDownLatch(1);
        var interrupted = new CountDownLatch(1);
        var exit = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            control.submit(executor, limiter, () -> {
                entered.countDown();
                try {
                    exit.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException ex) {
                    interrupted.countDown();
                    try {
                        exit.await(5, TimeUnit.SECONDS);
                    } catch (InterruptedException secondInterrupt) {
                        Thread.currentThread().interrupt();
                    }
                }
            });
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS));
                control.cancel();
                assertTrue(interrupted.await(5, TimeUnit.SECONDS));
                assertEquals(0, limiter.availablePermits());
            } finally {
                exit.countDown();
            }
            executor.shutdown();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
            control.cancel();
            assertEquals(1, limiter.availablePermits());
        }
    }

    @Test
    void shouldCancelExecution() {
        LoadTestExecutionControl control = new LoadTestExecutionControl();
        assertFalse(control.isCancelled());
        control.cancel();
        assertTrue(control.isCancelled());
    }

    @Test
    void shouldThrowWhenCancelled() {
        LoadTestCancellationToken token = new LoadTestCancellationToken();
        token.cancel();
        assertThrows( LoadTestCancelledException.class, token::throwIfCancelled );
    }

    @Test
    void shouldCancelRegisteredTasks() {
        LoadTestExecutionControl control = new LoadTestExecutionControl();

        Future<Void> future = mock(Future.class);

        control.register(future);
        control.cancel();
        verify(future).cancel(true);
    }

    @Test
    void shouldCancelTasksRegisteredAfterCancellation() {

        LoadTestExecutionControl control = new LoadTestExecutionControl();
        Future<Void> future = mock(Future.class);

        control.cancel();
        control.register(future);
        verify(future).cancel(true);
    }
}
