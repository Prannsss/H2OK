package com.h2ok.prannsss.app.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Observer;

import java.util.Objects;

/**
 * A view model's hold on one data source (for example a Firestore listener) that has no lifecycle
 * of its own, and that can be paused while the screen is out of sight.
 *
 * <p>A screen that sits in a saved tab back stack keeps its view model alive. A plain
 * {@code observeForever} would then keep the listener running and recompute the screen state on
 * the main thread for every change, for a screen nobody is looking at. While paused, the source
 * has no observer, so its listener is removed; resuming observes it again and the last value
 * arrives at once, followed by fresh data.
 *
 * @param <T> the value type of the source
 */
public final class PausableSource<T> {

    private final Observer<T> observer;
    @Nullable
    private LiveData<T> source;
    private boolean paused;

    /**
     * Creates a holder with no source yet.
     *
     * @param observer receives every value of the source while it is not paused
     */
    public PausableSource(@NonNull Observer<T> observer) {
        this.observer = Objects.requireNonNull(observer, "observer");
    }

    /**
     * Starts following a source, letting go of the previous one. Following starts at once unless
     * the screen is paused, in which case it starts on {@link #resume()}.
     *
     * @param next the source to follow
     */
    public void attach(@NonNull LiveData<T> next) {
        Objects.requireNonNull(next, "next");
        detach();
        source = next;
        if (!paused) {
            next.observeForever(observer);
        }
    }

    /** Stops following the current source, if any. */
    public void detach() {
        LiveData<T> current = source;
        source = null;
        if (current != null && !paused) {
            current.removeObserver(observer);
        }
    }

    /** Removes the observer but remembers the source, for a screen that went out of sight. */
    public void pause() {
        if (paused) {
            return;
        }
        paused = true;
        if (source != null) {
            source.removeObserver(observer);
        }
    }

    /** Observes the remembered source again, for a screen that came back. */
    public void resume() {
        if (!paused) {
            return;
        }
        paused = false;
        if (source != null) {
            source.observeForever(observer);
        }
    }

    /** Tells whether the source is currently being observed, for tests. */
    public boolean isObserving() {
        return source != null && !paused;
    }
}
