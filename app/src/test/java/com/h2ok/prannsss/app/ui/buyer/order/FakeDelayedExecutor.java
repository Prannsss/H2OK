package com.h2ok.prannsss.app.ui.buyer.order;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

/** Test double that keeps tasks until the test runs them by hand. */
public class FakeDelayedExecutor implements DelayedExecutor {

    private final List<Runnable> tasks = new ArrayList<>();
    private long lastDelayMillis = -1L;

    /** Returns the delay asked for by the last {@link #postDelayed} call, or -1. */
    public long getLastDelayMillis() {
        return lastDelayMillis;
    }

    /** Returns how many tasks are waiting. */
    public int pendingCount() {
        return tasks.size();
    }

    /** Runs every waiting task once, in order. */
    public void runAll() {
        List<Runnable> copy = new ArrayList<>(tasks);
        tasks.clear();
        copy.forEach(Runnable::run);
    }

    @NonNull
    @Override
    public Cancellable postDelayed(@NonNull Runnable task, long delayMillis) {
        lastDelayMillis = delayMillis;
        tasks.add(task);
        return () -> tasks.remove(task);
    }
}
