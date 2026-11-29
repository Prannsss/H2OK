package com.h2ok.prannsss.app.ui.buyer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Objects;

/**
 * Wraps a one-time UI event so it is not replayed after a screen rotation.
 *
 * @param <T> the event type
 */
public final class ConsumableEvent<T> {

    private final T content;
    private boolean handled;

    /**
     * Creates an unhandled event.
     *
     * @param content the event payload, not null
     */
    public ConsumableEvent(@NonNull T content) {
        this.content = Objects.requireNonNull(content, "content");
    }

    /**
     * Returns the payload the first time it is called, and null afterwards.
     *
     * @return the payload, or null if already handled
     */
    @Nullable
    public T consume() {
        if (handled) {
            return null;
        }
        handled = true;
        return content;
    }

    /**
     * Returns the payload without consuming it.
     *
     * @return the payload
     */
    @NonNull
    public T peek() {
        return content;
    }
}
