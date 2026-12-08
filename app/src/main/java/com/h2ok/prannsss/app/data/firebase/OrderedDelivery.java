package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Does slow work (turning a snapshot into a list of model objects) on a background executor and
 * hands each result back on the main thread, in the order the jobs were submitted.
 *
 * <p>A result that finishes after a newer one was already delivered is dropped, and
 * {@link #dropPending()} drops everything still in flight (used when nobody listens any more).
 * Delivery runs on the executor given as {@code main}, so tests can use a direct executor and stay
 * synchronous. One instance serves one stream of results.
 */
final class OrderedDelivery {

    private final Executor work;
    private final Executor main;
    private final AtomicLong issued = new AtomicLong();
    /** Highest ticket already delivered or dropped. Only touched on the main thread. */
    private long settled;

    /**
     * Creates a delivery.
     *
     * @param work runs the jobs; with more than one thread results can finish out of order, and
     *     then the stale ones are dropped
     * @param main runs the delivery on the main thread
     */
    OrderedDelivery(@NonNull Executor work, @NonNull Executor main) {
        this.work = Objects.requireNonNull(work, "work");
        this.main = Objects.requireNonNull(main, "main");
    }

    /**
     * Runs a job in the background and delivers its result on the main thread.
     *
     * @param job the slow work; must not throw (turn failures into a result value)
     * @param receiver gets the result unless a newer one was delivered first
     * @param <T> the result type
     */
    <T> void submit(@NonNull Supplier<T> job, @NonNull Consumer<T> receiver) {
        Objects.requireNonNull(job, "job");
        Objects.requireNonNull(receiver, "receiver");
        long ticket = issued.incrementAndGet();
        work.execute(() -> {
            T value = job.get();
            main.execute(() -> {
                if (ticket > settled) {
                    settled = ticket;
                    receiver.accept(value);
                }
            });
        });
    }

    /** Forgets every job submitted so far; their results will not be delivered. Main thread. */
    void dropPending() {
        settled = issued.get();
    }
}
