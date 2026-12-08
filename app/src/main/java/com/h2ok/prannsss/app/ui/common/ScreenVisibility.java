package com.h2ok.prannsss.app.ui.common;

import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import java.util.Objects;

/**
 * Implemented by a view model that follows live data without a lifecycle of its own (through
 * {@link PausableSource}) and wants to stop while its screen is not on show, for example while the
 * screen waits in a saved tab back stack. Wire it with {@link #bind}.
 */
public interface ScreenVisibility {

    /** The screen is on show: follow the data. A view model starts out following. */
    void onScreenShown();

    /** The screen is out of sight: stop following the data. */
    void onScreenHidden();

    /**
     * Ties a view model to the visibility of a screen: shown from start to stop of the owner.
     *
     * @param viewOwner the view lifecycle of the screen
     * @param target the view model
     */
    static void bind(@NonNull LifecycleOwner viewOwner, @NonNull ScreenVisibility target) {
        Objects.requireNonNull(viewOwner, "viewOwner");
        Objects.requireNonNull(target, "target");
        viewOwner.getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override
            public void onStart(@NonNull LifecycleOwner owner) {
                target.onScreenShown();
            }

            @Override
            public void onStop(@NonNull LifecycleOwner owner) {
                target.onScreenHidden();
            }
        });
    }
}
