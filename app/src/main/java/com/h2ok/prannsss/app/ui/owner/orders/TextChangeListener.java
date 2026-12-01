package com.h2ok.prannsss.app.ui.owner.orders;

import android.text.Editable;
import android.text.TextWatcher;

import androidx.annotation.NonNull;

import java.util.Objects;

/** A {@link TextWatcher} that reports only the new text, once the text has changed. */
final class TextChangeListener implements TextWatcher {

    /** Receives the text after each change. */
    @FunctionalInterface
    interface Listener {
        /**
         * Called after the text changed.
         *
         * @param text the new text
         */
        void onTextChanged(@NonNull String text);
    }

    private final Listener listener;

    TextChangeListener(@NonNull Listener listener) {
        this.listener = Objects.requireNonNull(listener, "listener");
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        // Not needed.
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
        // Not needed.
    }

    @Override
    public void afterTextChanged(Editable s) {
        listener.onTextChanged(s.toString());
    }
}
