package com.loadpulse.api.application.service;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;

public class LoadTestExecutionControl {
    private final LoadTestCancellationToken token = new LoadTestCancellationToken();
    private final Set<Future<?>> tasks = ConcurrentHashMap.newKeySet();

    public LoadTestCancellationToken token() {
        return token;
    }

    public boolean isCancelled() {
        return token.isCancelled();
    }

    public void register(Future<?> future) {
        tasks.add(future);
        if (isCancelled()) {
            future.cancel(true);
        }
    }

    public void cancel() {
        token.cancel();
        cancelTasks();
    }

    void cancelTasks() {
        for (Future<?> task : tasks) {
            task.cancel(true);
        }
    }

    public void unregister(Future<?> future) {
        tasks.remove(future);
    }

    void submit(Executor executor, Semaphore limiter, Runnable request) {
        var task = new RequestTask(limiter, () -> {
            if (!isCancelled()) {
                request.run();
            }
        });
        register(task);
        if (!task.isCancelled()) {
            try {
                executor.execute(task);
            } catch (RuntimeException | Error failure) {
                task.cancel(false);
                throw failure;
            }
        }
    }

    private final class RequestTask extends FutureTask<Void> {
        private final Semaphore limiter;
        private final AtomicBoolean claimed = new AtomicBoolean();

        private RequestTask(Semaphore limiter, Runnable request) {
            super(request, null);
            this.limiter = limiter;
        }

        @Override
        public void run() {
            if (claimed.compareAndSet(false, true)) {
                try {
                    super.run();
                } finally {
                    release();
                }
            }
        }

        @Override
        protected void done() {
            // A cancelled Future can be done while its running body is still exiting.
            if (claimed.compareAndSet(false, true)) {
                release();
            }
        }

        private void release() {
            unregister(this);
            limiter.release();
        }
    }
}
