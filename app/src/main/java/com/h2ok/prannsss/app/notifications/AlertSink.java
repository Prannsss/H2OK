package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

/** Shows an {@link AlertMessage} to the person, normally as a system notification. */
@FunctionalInterface
public interface AlertSink {

    /**
     * Posts a message.
     *
     * @param message what to show, required
     */
    void post(@NonNull AlertMessage message);
}
