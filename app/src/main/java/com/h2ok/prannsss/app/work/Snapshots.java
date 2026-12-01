package com.h2ok.prannsss.app.work;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Result;

import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Turns a repository's live data into a single current value for background work. A worker thread
 * calls {@link #first}; the observation itself happens on the main thread (LiveData requires it) and
 * ends as soon as the first result arrives or the timeout passes, so no observer is left behind.
 *
 * <p><b>Threading:</b> call {@link #first} from a background thread only. Called on the main thread
 * with the default executor it would wait for itself and time out.
 */
@Singleton
public final class Snapshots {

    /** How long {@link #first} waits for the first result by default. */
    public static final long DEFAULT_TIMEOUT_MILLIS = 20_000L;

    private final Executor mainThread;
    private final long timeoutMillis;

    /** Creates the helper with the main looper and the default timeout. */
    @Inject
    public Snapshots() {
        this(new Handler(Looper.getMainLooper())::post, DEFAULT_TIMEOUT_MILLIS);
    }

    /**
     * Creates the helper.
     *
     * @param mainThread runs observer work where LiveData may be observed, required
     * @param timeoutMillis how long to wait for the first result, above zero
     */
    public Snapshots(@NonNull Executor mainThread, long timeoutMillis) {
        this.mainThread = Objects.requireNonNull(mainThread, "mainThread");
        if (timeoutMillis <= 0) {
            throw new IllegalArgumentException("timeoutMillis must be above zero: " + timeoutMillis);
        }
        this.timeoutMillis = timeoutMillis;
    }

    /**
     * Waits for the first value of a live result. A repository's live data holds no value while it
     * is still loading; the first value it gets, success or failure, is returned.
     *
     * @param source creates the live data; it is called on the main thread, required
     * @param <T> the result's value type
     * @return the first result, or a NETWORK failure when nothing arrived in time, or a CANCELLED
     *         failure when the waiting thread was interrupted
     */
    @NonNull
    public <T> Result<T> first(@NonNull Supplier<LiveData<Result<T>>> source) {
        Objects.requireNonNull(source, "source");
        Watch<T> watch = new Watch<>();
        CountDownLatch done = new CountDownLatch(1);
        mainThread.execute(() -> watch.attach(source.get(), done));
        try {
            if (done.await(timeoutMillis, TimeUnit.MILLISECONDS)) {
                return watch.value.get();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            watch.abandon(mainThread);
            return Result.failure(new AppError(AppError.Kind.CANCELLED, "Interrupted while loading", e));
        }
        watch.abandon(mainThread);
        return Result.failure(AppError.of(AppError.Kind.NETWORK, "Timed out while loading"));
    }

    /** One observation: attaches on the main thread, detaches itself after the first value. */
    private static final class Watch<T> {

        final AtomicReference<Result<T>> value = new AtomicReference<>();
        private final AtomicBoolean abandoned = new AtomicBoolean();
        private LiveData<Result<T>> live;
        private Observer<Result<T>> observer;

        void attach(LiveData<Result<T>> source, CountDownLatch done) {
            if (abandoned.get()) {
                return;
            }
            live = source;
            observer = new Observer<Result<T>>() {
                @Override
                public void onChanged(Result<T> result) {
                    if (result == null) {
                        return;
                    }
                    value.compareAndSet(null, result);
                    source.removeObserver(this);
                    done.countDown();
                }
            };
            source.observeForever(observer);
        }

        void abandon(Executor mainThread) {
            abandoned.set(true);
            mainThread.execute(() -> {
                if (live != null && observer != null) {
                    live.removeObserver(observer);
                }
            });
        }
    }
}
