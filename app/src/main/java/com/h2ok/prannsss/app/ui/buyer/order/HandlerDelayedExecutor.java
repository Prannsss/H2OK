package com.h2ok.prannsss.app.ui.buyer.order;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import java.util.Objects;

/** {@link DelayedExecutor} on the main looper. */
public final class HandlerDelayedExecutor implements DelayedExecutor {

    private final Handler handler = new Handler(Looper.getMainLooper());

    @NonNull
    @Override
    public Cancellable postDelayed(@NonNull Runnable task, long delayMillis) {
        Objects.requireNonNull(task, "task");
        handler.postDelayed(task, delayMillis);
        return () -> handler.removeCallbacks(task);
    }
}
