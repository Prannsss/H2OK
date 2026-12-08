package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.NonNull;

/** Shows and removes the buyer's order tracker notification. A seam so the logic runs without Android. */
public interface TrackerSink {

    /**
     * Shows the tracker of an order, or updates it in place (same notification id).
     *
     * @param orderId the order, required
     * @param title the headline, required
     * @param body the detail line, required
     * @param step the steps done, 0 to {@code totalSteps}
     * @param totalSteps the number of steps of the bar
     * @param finished true for the final Delivered state, which removes itself after a short time
     */
    void show(@NonNull String orderId, @NonNull String title, @NonNull String body, int step, int totalSteps,
            boolean finished);

    /**
     * Removes the tracker of an order if it is showing.
     *
     * @param orderId the order, required
     */
    void cancel(@NonNull String orderId);
}
