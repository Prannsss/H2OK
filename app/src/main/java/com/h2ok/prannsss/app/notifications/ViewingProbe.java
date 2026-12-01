package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

/** Tells whether the person is looking at an order screen right now. */
@FunctionalInterface
public interface ViewingProbe {

    /**
     * Checks whether the app is in the foreground showing the tracking screen of an order.
     *
     * @param orderId the order, required
     * @return true when that order's screen is in front, so a system notification would only repeat it
     */
    boolean isViewingOrder(@NonNull String orderId);
}
