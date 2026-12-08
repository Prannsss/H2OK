package com.h2ok.prannsss.app.data.firebase;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.google.firebase.firestore.ListenerRegistration;
import com.h2ok.prannsss.app.core.Result;

/**
 * A LiveData that attaches a Firestore listener in {@code onActive()} and removes it in
 * {@code onInactive()}, so no listener outlives its observers.
 *
 * @param <T> the value type
 */
final class SnapshotLiveData<T> extends LiveData<Result<T>> {

    /** Attaches a listener that reports results to a sink. */
    @FunctionalInterface
    interface Source<T> {
        /**
         * Starts listening.
         *
         * @param sink receives each new result on the main thread
         * @return the registration used to stop listening
         */
        ListenerRegistration listen(Sink<T> sink);
    }

    /** Receives results from a {@link Source}. */
    @FunctionalInterface
    interface Sink<T> {
        void accept(Result<T> result);
    }

    private final Source<T> source;
    private final Runnable onStop;
    private ListenerRegistration registration;

    SnapshotLiveData(@NonNull Source<T> source) {
        this(source, () -> { });
    }

    /**
     * Creates the live data.
     *
     * @param source attaches the listener
     * @param onStop runs on the main thread when the listener is removed, for example to drop
     *     results that are still being prepared
     */
    SnapshotLiveData(@NonNull Source<T> source, @NonNull Runnable onStop) {
        this.source = source;
        this.onStop = onStop;
    }

    @Override
    protected void onActive() {
        registration = source.listen(this::setValue);
    }

    @Override
    protected void onInactive() {
        if (registration != null) {
            registration.remove();
            registration = null;
        }
        onStop.run();
    }
}
