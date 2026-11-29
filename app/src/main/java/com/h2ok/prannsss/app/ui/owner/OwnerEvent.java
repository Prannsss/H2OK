package com.h2ok.prannsss.app.ui.owner;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * A one-shot value delivered through LiveData, for example a Snackbar message. The first call to
 * {@link #consume()} returns the content and later calls return null.
 *
 * @param <T> the content type
 */
public final class OwnerEvent<T> {

    private final T content;
    private boolean handled;

    /**
     * Creates an event.
     *
     * @param content what to deliver
     */
    public OwnerEvent(@NonNull T content) {
        this.content = Objects.requireNonNull(content, "content");
    }

    /**
     * Returns the content once.
     *
     * @return the content the first time, null afterwards
     */
    public synchronized T consume() {
        if (handled) {
            return null;
        }
        handled = true;
        return content;
    }

    /** Returns the content without consuming it, for tests. */
    @NonNull
    public T peek() {
        return content;
    }
}
