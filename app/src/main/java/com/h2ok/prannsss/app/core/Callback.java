package com.h2ok.prannsss.app.core;

import androidx.annotation.NonNull;

/**
 * Receives the outcome of an asynchronous operation. Always invoked on the main thread.
 *
 * @param <T> the value type
 */
@FunctionalInterface
public interface Callback<T> {

    /**
     * Called once when the operation finishes.
     *
     * @param result the outcome, not null
     */
    void onResult(@NonNull Result<T> result);
}
