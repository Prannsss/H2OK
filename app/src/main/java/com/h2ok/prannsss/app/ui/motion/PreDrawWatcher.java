package com.h2ok.prannsss.app.ui.motion;

import android.view.View;
import android.view.ViewTreeObserver;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * Runs a step before the frames of a view are drawn, until the step says it is done, and always
 * removes itself from the same {@link ViewTreeObserver} it was added to.
 *
 * <p>This matters because a view that is already detached hands out a different, private observer
 * from {@link View#getViewTreeObserver()}: removing a listener through it silently does nothing,
 * and the listener would stay on the window's observer for the whole life of the activity, run on
 * every frame and keep the dead view tree in memory. The watcher remembers the observer it used,
 * leaves it when the view detaches, and joins the new window's observer when the view attaches
 * again.
 */
final class PreDrawWatcher
        implements ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {

    private final View view;
    private final BooleanSupplier step;
    @Nullable
    private ViewTreeObserver observer;
    private boolean running;

    /**
     * Creates a watcher; call {@link #start()} to begin.
     *
     * @param view the view whose frames are watched
     * @param step runs before each frame; returns true when it has finished and the watcher
     *     should stop
     */
    PreDrawWatcher(@NonNull View view, @NonNull BooleanSupplier step) {
        this.view = Objects.requireNonNull(view, "view");
        this.step = Objects.requireNonNull(step, "step");
    }

    /** Starts watching: now when the view is attached, otherwise when it attaches. */
    void start() {
        if (running) {
            return;
        }
        running = true;
        view.addOnAttachStateChangeListener(this);
        if (view.isAttachedToWindow()) {
            join();
        }
    }

    /** Stops watching and leaves the observer. Safe to call at any time, also twice. */
    void stop() {
        running = false;
        view.removeOnAttachStateChangeListener(this);
        leave();
    }

    /** Tells whether the watcher is waiting for frames. */
    boolean isRunning() {
        return running;
    }

    /** Tells whether the watcher is registered on a window observer right now. */
    boolean isRegistered() {
        return observer != null;
    }

    private void join() {
        if (observer == null) {
            observer = view.getViewTreeObserver();
            observer.addOnPreDrawListener(this);
        }
    }

    private void leave() {
        ViewTreeObserver old = observer;
        observer = null;
        if (old != null && old.isAlive()) {
            old.removeOnPreDrawListener(this);
        }
    }

    @Override
    public boolean onPreDraw() {
        if (step.getAsBoolean()) {
            stop();
        }
        return true;
    }

    @Override
    public void onViewAttachedToWindow(@NonNull View v) {
        if (running) {
            join();
        }
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull View v) {
        // Called while the view still has its window observer, so the removal really works.
        leave();
    }
}
