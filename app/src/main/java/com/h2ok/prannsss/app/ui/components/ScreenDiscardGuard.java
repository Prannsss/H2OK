package com.h2ok.prannsss.app.ui.components;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.OnBackPressedDispatcher;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import java.util.Objects;

/**
 * Asks "Discard your changes?" before an edit screen with unsaved changes is left by the back
 * key or the toolbar's back arrow. A screen without changes is left at once.
 */
public final class ScreenDiscardGuard {

    private final Fragment fragment;
    private final SheetDiscardGuard.DirtySource source;
    private final OnBackPressedCallback callback;

    private ScreenDiscardGuard(Fragment fragment, SheetDiscardGuard.DirtySource source) {
        this.fragment = fragment;
        this.source = source;
        this.callback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                requestLeave();
            }
        };
    }

    /**
     * Installs the guard for as long as the fragment's view lives.
     *
     * @param fragment the edit screen, its view must exist
     * @param source tells whether the screen holds unsaved changes
     * @return the guard; call {@link #requestLeave()} from the toolbar's back arrow
     */
    @NonNull
    public static ScreenDiscardGuard attach(@NonNull Fragment fragment,
            @NonNull SheetDiscardGuard.DirtySource source) {
        ScreenDiscardGuard guard = new ScreenDiscardGuard(
                Objects.requireNonNull(fragment, "fragment"),
                Objects.requireNonNull(source, "source"));
        fragment.requireActivity().getOnBackPressedDispatcher()
                .addCallback(fragment.getViewLifecycleOwner(), guard.callback);
        return guard;
    }

    /** Leaves the screen, asking first when it holds unsaved changes. */
    public void requestLeave() {
        if (source.isDirty()) {
            ConfirmDialog.confirmDiscard(fragment.requireContext(), this::leave);
        } else {
            leave();
        }
    }

    private void leave() {
        OnBackPressedDispatcher dispatcher = fragment.requireActivity().getOnBackPressedDispatcher();
        // Hand the back press on to whoever handles it after this guard (the navigation).
        callback.setEnabled(false);
        dispatcher.onBackPressed();
        callback.setEnabled(true);
    }
}
