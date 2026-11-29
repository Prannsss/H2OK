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
    private ListenerRegistration registration;

    SnapshotLiveData(@NonNull Source<T> source) {
        this.source = source;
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
    }
}
