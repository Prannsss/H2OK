package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.Task;
import com.h2ok.prannsss.app.core.AppError;
import com.h2ok.prannsss.app.core.Callback;
import com.h2ok.prannsss.app.core.Result;

/** Bridges Play Services {@link Task}s to {@link Callback}s. */
final class TaskResults {

    private TaskResults() {
    }

    /** Delivers success (null value) or the mapped error of a task to the callback. */
    static void deliverVoid(@NonNull Task<?> task, @NonNull Callback<Void> callback) {
        task.addOnCompleteListener(t -> {
            if (t.isSuccessful()) {
                callback.onResult(Result.success(null));
            } else {
                callback.onResult(Result.failure(ErrorMapper.map(t.getException())));
            }
        });
    }

    /** Delivers a failure for a task or conversion problem. */
    static <T> void fail(@NonNull Callback<T> callback, Throwable error) {
        callback.onResult(Result.failure(ErrorMapper.map(error)));
    }

    /** Builds the error used when stored data cannot be converted. */
    static AppError corrupt(RuntimeException e) {
        return new AppError(AppError.Kind.UNKNOWN, "Stored data is invalid: " + e.getMessage(), e);
    }
}
