package com.h2ok.prannsss.app.notifications.push;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.notifications.AlertMessage;
import com.h2ok.prannsss.app.notifications.AlertSink;
import com.h2ok.prannsss.app.notifications.AlertTarget;
import com.h2ok.prannsss.app.notifications.NotificationChannelId;
import com.h2ok.prannsss.app.notifications.NotificationPrefs;
import com.h2ok.prannsss.app.notifications.NotificationType;
import com.h2ok.prannsss.app.notifications.PostingPermission;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * The buyer's order tracker: one updatable notification per active order, driven by push messages
 * ({@link #onStatus}) and by the in-app live order list ({@link #onBuyerOrders}). Both use the same
 * notification id per order (shared with the in-app inbox alert), so they update one notification
 * instead of stacking two. Shows nothing
 * unless the master and Order updates switches are on and posting is allowed.
 *
 * <p>Thread-safe: pushes arrive on a background thread, the in-app list on the main thread.
 */
@Singleton
public final class BuyerOrderTracker {

    private final TrackerSink sink;
    private final AlertSink alerts;
    private final NotificationPrefs prefs;
    private final PostingPermission permission;
    private final PushTexts texts;

    /** The last shown state per order, so it can be shown again after another alert took its place. */
    private final Map<String, Shown> shown = new HashMap<>();
    /** The last status seen on the in-app list per order. */
    private final Map<String, OrderStatus> seen = new HashMap<>();
    private boolean baselined;

    /**
     * Creates the tracker.
     *
     * @param sink shows the tracker notification, required
     * @param alerts posts a normal status notification when an order ends, required
     * @param prefs the notification switches, required
     * @param permission tells whether posting is allowed, required
     * @param texts the app's words, required
     */
    @Inject
    public BuyerOrderTracker(@NonNull TrackerSink sink, @NonNull AlertSink alerts,
            @NonNull NotificationPrefs prefs, @NonNull PostingPermission permission, @NonNull PushTexts texts) {
        this.sink = Objects.requireNonNull(sink, "sink");
        this.alerts = Objects.requireNonNull(alerts, "alerts");
        this.prefs = Objects.requireNonNull(prefs, "prefs");
        this.permission = Objects.requireNonNull(permission, "permission");
        this.texts = Objects.requireNonNull(texts, "texts");
    }

    /**
     * Returns the notification id used for everything the buyer sees about one order (the tracker,
     * the final status notification and the in-app alert), so they replace each other.
     *
     * @param orderId the order, required
     * @return a stable id
     */
    public static int notificationId(@NonNull String orderId) {
        return ("buyerOrder:" + Objects.requireNonNull(orderId, "orderId")).hashCode();
    }

    /**
     * Applies a status that arrived by push.
     *
     * @param orderId the order, required
     * @param orderNumber the order number, or null
     * @param status the new status, required
     * @param pushTitle the headline the push carried, used for an ended order, or null
     * @param pushBody the detail text the push carried, or null
     */
    public synchronized void onStatus(@NonNull String orderId, @Nullable String orderNumber,
            @NonNull OrderStatus status, @Nullable String pushTitle, @Nullable String pushBody) {
        apply(orderId, orderNumber, status, pushTitle, pushBody);
    }

    /**
     * Follows the buyer's live order list while the app is open. The first list is only a baseline; later
     * a changed status updates that order's tracker; an order that ended swaps it for a normal status
     * notification (the buyer's inbox alert, which uses the same id, may replace that with its own words).
     *
     * @param orders the buyer's orders, required
     */
    public synchronized void onBuyerOrders(@NonNull List<Order> orders) {
        Objects.requireNonNull(orders, "orders");
        for (Order order : orders) {
            OrderStatus before = seen.put(order.getId(), order.getStatus());
            if (baselined && before != order.getStatus()) {
                apply(order.getId(), order.getNumber().isPending() ? null : order.getNumber().getValue(),
                        order.getStatus(), null, null);
            }
        }
        baselined = true;
    }

    /**
     * Tells whether the tracker already shows (or showed) this order, so a plain alert about the same
     * order would only repeat it.
     *
     * @param orderId the order, required
     * @return true while the order is tracked
     */
    public synchronized boolean isTracking(@NonNull String orderId) {
        return shown.containsKey(Objects.requireNonNull(orderId, "orderId"));
    }

    /** Forgets what was seen. Call it when listening stops (sign-out). */
    public synchronized void reset() {
        shown.clear();
        seen.clear();
        baselined = false;
    }

    private void apply(String orderId, @Nullable String orderNumber, OrderStatus status,
            @Nullable String pushTitle, @Nullable String pushBody) {
        if (!prefs.isAllowed(NotificationType.ORDER_UPDATES)) {
            sink.cancel(orderId);
            shown.remove(orderId);
            return;
        }
        OrderTrackerPlan plan = OrderTrackerPlan.of(status);
        switch (plan.getAction()) {
            case TRACK:
            case FINISH:
                Shown state = new Shown(plan, orderNumber);
                shown.put(orderId, state);
                if (permission.canPost()) {
                    show(orderId, state);
                }
                break;
            case END:
                shown.remove(orderId);
                sink.cancel(orderId);
                postEnded(orderId, orderNumber, pushTitle, pushBody);
                break;
            case NONE:
            default:
                break;
        }
    }

    private void postEnded(String orderId, @Nullable String orderNumber, @Nullable String title,
            @Nullable String body) {
        if (!permission.canPost()) {
            return;
        }
        String headline = title != null ? title : texts.fallbackTitle(PushKind.ORDER_STATUS, orderNumber);
        String detail = body != null ? body : texts.fallbackBody(PushKind.ORDER_STATUS);
        alerts.post(new AlertMessage(NotificationChannelId.ORDERS, AlertTarget.BUYER_TRACKING, orderId, headline,
                detail, notificationId(orderId)));
    }

    private void show(String orderId, Shown state) {
        OrderTrackerPlan.Label label = Objects.requireNonNull(state.plan.getLabel());
        sink.show(orderId, texts.trackerTitle(label, state.orderNumber), texts.trackerBody(label),
                state.plan.getStep(), OrderTrackerPlan.TOTAL_STEPS,
                state.plan.getAction() == OrderTrackerPlan.Action.FINISH);
    }

    /** What was last shown for an order. */
    private static final class Shown {
        private final OrderTrackerPlan plan;
        @Nullable
        private final String orderNumber;

        Shown(OrderTrackerPlan plan, @Nullable String orderNumber) {
            this.plan = plan;
            this.orderNumber = orderNumber;
        }
    }
}
