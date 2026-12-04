package com.loadpulse.api.application.service;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import com.loadpulse.api.application.exception.LoadTestCancelledException;

public class LoadTestCancellationToken {

    private final CountDownLatch cancellation = new CountDownLatch(1);
    private boolean completed;

    public synchronized void cancel() {
        if (!completed) {
            cancellation.countDown();
        }
    }

    public boolean isCancelled() {
        return cancellation.getCount() == 0;
    }

    public void throwIfCancelled() {
        if (isCancelled()) {
            throw new LoadTestCancelledException("Load test execution was cancelled");
        }
    }

    void awaitCancellation(long nanos) throws InterruptedException {
        cancellation.await(nanos, TimeUnit.NANOSECONDS);
    }

    synchronized void complete() {
        throwIfCancelled();
        completed = true;
    }
}
