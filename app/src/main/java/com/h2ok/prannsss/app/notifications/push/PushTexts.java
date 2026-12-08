package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** The app's own words for push notifications, used when a push brings none and for the tracker. */
public interface PushTexts {

    /**
     * Returns the tracker headline, for example "Out for delivery · WR-0142".
     *
     * @param label the step, required
     * @param orderNumber the order number, or null to show the step alone
     * @return the headline
     */
    @NonNull
    String trackerTitle(@NonNull OrderTrackerPlan.Label label, @Nullable String orderNumber);

    /**
     * Returns the tracker detail line of a step.
     *
     * @param label the step, required
     * @return the detail line
     */
    @NonNull
    String trackerBody(@NonNull OrderTrackerPlan.Label label);

    /**
     * Returns the headline to use when a push carries none.
     *
     * @param kind the kind, required
     * @param orderNumber the order number, or null
     * @return the headline
     */
    @NonNull
    String fallbackTitle(@NonNull PushKind kind, @Nullable String orderNumber);

    /**
     * Returns the detail text to use when a push carries none.
     *
     * @param kind the kind, required
     * @return the detail text
     */
    @NonNull
    String fallbackBody(@NonNull PushKind kind);
}
