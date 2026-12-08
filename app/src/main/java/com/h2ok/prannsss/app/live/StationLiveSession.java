package com.h2ok.prannsss.app.live;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.live.LiveSummary;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.notifications.AlertEngine;
import com.h2ok.prannsss.app.notifications.AlertSink;
import com.h2ok.prannsss.app.notifications.AlertTexts;
import com.h2ok.prannsss.app.notifications.PostingPermission;

import java.util.List;
import java.util.Objects;

/**
 * The logic of one run of the live service, free of Android: each new version of the owner's queue
 * raises the "New order" alert for PENDING orders that were not in the first list (through the shared
 * {@link AlertEngine}, so the id matches the push message), and yields the counts for the ongoing
 * notification. The sink decides whether an alert is shown, so the notification switches apply.
 */
public final class StationLiveSession {

    private final AlertEngine engine;

    /**
     * Starts a session; the first list it sees is only a baseline and never alerts.
     *
     * @param sink where alerts go; pass the filtering sink so the switches apply, required
     * @param permission tells whether posting is allowed, required
     * @param texts the alert words, required
     */
    public StationLiveSession(@NonNull AlertSink sink, @NonNull PostingPermission permission,
            @NonNull AlertTexts texts) {
        this.engine = new AlertEngine(Objects.requireNonNull(sink, "sink"),
                Objects.requireNonNull(permission, "permission"), Objects.requireNonNull(texts, "texts"),
                orderId -> false);
    }

    /**
     * Handles a new version of the owner's queue.
     *
     * @param queue the app orders in any order, required
     * @return the counts to show
     */
    @NonNull
    public LiveSummary onQueue(@NonNull List<Order> queue) {
        Objects.requireNonNull(queue, "queue");
        engine.onOwnerQueue(queue);
        return LiveSummary.of(queue);
    }
}
