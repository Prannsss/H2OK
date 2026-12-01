package com.h2ok.prannsss.app.work;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;

import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Waits for the result of a repository call that reports through a {@link Callback}. For background
 * threads only: the calling thread blocks, so never use it on the main thread.
 */
public final class CallbackAwait {

    /** How long {@link #result(Consumer)} waits by default. */
    public static final long DEFAULT_TIMEOUT_MILLIS = 30_000L;

    private CallbackAwait() {
    }

    /**
     * Starts a call and waits for its result.
     *
     * @param start starts the call with the callback to pass, required
     * @param timeoutMillis how long to wait, above zero
     * @param <T> the result's value type
     * @return the result, a NETWORK failure on timeout, or a CANCELLED failure when interrupted
     */
    @NonNull
    public static <T> Result<T> result(@NonNull Consumer<Callback<T>> start, long timeoutMillis) {
        Objects.requireNonNull(start, "start");
        AtomicReference<Result<T>> box = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        start.accept(r -> {
            box.compareAndSet(null, r);
            done.countDown();
        });
        try {
            if (done.await(timeoutMillis, TimeUnit.MILLISECONDS)) {
                return box.get();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.failure(new AppError(AppError.Kind.CANCELLED, "Interrupted while saving", e));
        }
        return Result.failure(AppError.of(AppError.Kind.NETWORK, "Timed out while saving"));
    }

    /**
     * Starts a call and waits for its result, with the default timeout.
     *
     * @param start starts the call with the callback to pass, required
     * @param <T> the result's value type
     * @return the result
     */
    @NonNull
    public static <T> Result<T> result(@NonNull Consumer<Callback<T>> start) {
        return result(start, DEFAULT_TIMEOUT_MILLIS);
    }
}
