package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * The one place that enforces the notification switches at posting time: a message whose kind (or the
 * master switch) is off is dropped, everything else goes on to the real sink. Every alerter posts
 * through this sink, so a new alert cannot forget the check.
 */
@Singleton
public final class FilteringAlertSink implements AlertSink {

    private final AlertSink delegate;
    private final NotificationPrefs prefs;

    /**
     * Creates the filter on top of the system sink.
     *
     * @param delegate the sink that really posts, required
     * @param prefs the notification switches, required
     */
    @Inject
    public FilteringAlertSink(@NonNull SystemAlertSink delegate, @NonNull NotificationPrefs prefs) {
        this((AlertSink) delegate, prefs);
    }

    /**
     * Creates the filter on top of any sink.
     *
     * @param delegate the sink that really posts, required
     * @param prefs the notification switches, required
     */
    public FilteringAlertSink(@NonNull AlertSink delegate, @NonNull NotificationPrefs prefs) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.prefs = Objects.requireNonNull(prefs, "prefs");
    }

    @Override
    public void post(@NonNull AlertMessage message) {
        Objects.requireNonNull(message, "message");
        if (prefs.isAllowed(NotificationType.of(message.getTarget()))) {
            delegate.post(message);
        }
    }
}
