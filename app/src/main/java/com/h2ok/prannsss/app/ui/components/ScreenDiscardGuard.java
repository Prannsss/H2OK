package com.h2ok.prannsss.app.ui.components;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.OnBackPressedDispatcher;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;

import com.h2ok.prannsss.app.R;

import java.util.Objects;

/**
 * Asks "Discard your changes?" before an edit screen with unsaved changes is left by the back
 * key or the toolbar's back arrow. A screen without changes is left at once.
 */
public final class ScreenDiscardGuard {

    private final Fragment fragment;
    private final SheetDiscardGuard.DirtySource source;
    private final OnBackPressedCallback callback;
    @StringRes
    private final int titleRes;
    @StringRes
    private final int messageRes;

    private ScreenDiscardGuard(Fragment fragment, SheetDiscardGuard.DirtySource source,
            @StringRes int titleRes, @StringRes int messageRes) {
        this.fragment = fragment;
        this.source = source;
        this.titleRes = titleRes;
        this.messageRes = messageRes;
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
        return attach(fragment, source, R.string.confirm_discard_title, R.string.confirm_discard_message);
    }

    /**
     * Installs the guard with its own question, for screens whose work is not "changes", such as
     * an order that is being built.
     *
     * @param fragment the screen, its view must exist
     * @param source tells whether the screen holds something that would be lost
     * @param titleRes the question, for example "Discard this order?"
     * @param messageRes the explanation under it
     * @return the guard; call {@link #requestLeave()} from the toolbar's back arrow
     */
    @NonNull
    public static ScreenDiscardGuard attach(@NonNull Fragment fragment,
            @NonNull SheetDiscardGuard.DirtySource source, @StringRes int titleRes,
            @StringRes int messageRes) {
        ScreenDiscardGuard guard = new ScreenDiscardGuard(
                Objects.requireNonNull(fragment, "fragment"),
                Objects.requireNonNull(source, "source"), titleRes, messageRes);
        fragment.requireActivity().getOnBackPressedDispatcher()
                .addCallback(fragment.getViewLifecycleOwner(), guard.callback);
        return guard;
    }

    /** Leaves the screen, asking first when it holds unsaved changes. */
    public void requestLeave() {
        if (source.isDirty()) {
            ConfirmDialog.with(fragment.requireContext())
                    .title(titleRes)
                    .message(messageRes)
                    .confirmLabel(R.string.confirm_discard_action)
                    .cancelLabel(R.string.confirm_keep_editing)
                    .destructive(true)
                    .onConfirm(this::leave)
                    .show();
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
