package com.h2ok.prannsss.app.data.firebase;

import android.os.Handler;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.Task;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Delivers the result of a Firestore write as soon as it is accepted locally.
 *
 * <p>A {@code WriteBatch.commit()} task only completes when the server confirms the write, so
 * while the device is offline it stays pending until the connection returns. Firestore has
 * already applied the batch to its local cache by then (listeners see it at once, and it is
 * queued for upload), so waiting would only freeze the screen. This class therefore:
 * <ul>
 *   <li>offline: calls back with success immediately after {@code commit()} was called;</li>
 *   <li>online: waits for the server, so a real failure such as PERMISSION_DENIED is reported,
 *       but gives up waiting after {@link #ONLINE_ACK_TIMEOUT_MS} (a connection that dropped
 *       without notice) and calls back with success, since the write is queued anyway;</li>
 *   <li>if the server rejects a write after success was already reported, it is logged (the local
 *       cache then rolls the change back).</li>
 * </ul>
 * Exactly one result is ever delivered.
 */
final class LocalWriteAck {

    /** How long an online write may stay unconfirmed before it counts as accepted locally. */
    static final long ONLINE_ACK_TIMEOUT_MS = 5_000L;

    private static final String TAG = "LocalWriteAck";

    private final Handler mainHandler;

    LocalWriteAck(@NonNull Handler mainHandler) {
        this.mainHandler = Objects.requireNonNull(mainHandler, "mainHandler");
    }

    /**
     * Watches a committed write and delivers one result.
     *
     * @param commit the task returned by {@code commit()}
     * @param online whether the device was online when the write was made
     * @param value the value delivered on success
     * @param callback receives the result
     * @param <T> the value type
     */
    <T> void deliver(@NonNull Task<Void> commit, boolean online, T value,
            @NonNull Callback<T> callback) {
        AtomicBoolean done = new AtomicBoolean(false);
        Runnable acceptLocally = () -> {
            if (done.compareAndSet(false, true)) {
                callback.onResult(Result.success(value));
            }
        };
        commit.addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                acceptLocally.run();
            } else if (done.compareAndSet(false, true)) {
                callback.onResult(Result.failure(ErrorMapper.map(t.getException())));
            } else {
                Log.e(TAG, "Write was rejected after it was accepted locally", t.getException());
            }
        });
        if (online) {
            mainHandler.postDelayed(acceptLocally, ONLINE_ACK_TIMEOUT_MS);
        } else {
            acceptLocally.run();
        }
    }
}
