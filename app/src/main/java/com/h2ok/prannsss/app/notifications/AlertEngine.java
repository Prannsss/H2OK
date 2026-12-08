package com.h2ok.prannsss.app.notifications;

import androidx.annotation.NonNull;

import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.OrderStatus;
import com.h2ok.prannsss.app.ui.owner.sales.SaleItemSummary;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Decides which live updates deserve a system notification (spec section 7: in-app only, no push).
 * Pure Java: the Android pieces are behind {@link AlertSink}, {@link PostingPermission} and
 * {@link ViewingProbe}.
 *
 * <p>Rules:
 * <ul>
 *   <li>The first list after {@link #reset()} is only a baseline: everything in it counts as seen, so
 *       starting the listener never floods the phone with old items.</li>
 *   <li>Later lists alert for each item not seen before: an unread inbox item for the buyer, a
 *       {@code PENDING} order for the owner. Ids are remembered so an item alerts once.</li>
 *   <li>Without the notification permission nothing is posted (items still count as seen).</li>
 *   <li>A buyer alert is skipped while the app is in front on that very order's tracking screen.</li>
 * </ul>
 */
public final class AlertEngine {

    private final AlertSink sink;
    private final PostingPermission permission;
    private final AlertTexts texts;
    private final ViewingProbe probe;

    private final Set<String> seenInbox = new HashSet<>();
    private final Set<String> seenOrders = new HashSet<>();
    private boolean inboxBaselined;
    private boolean queueBaselined;

    /**
     * Creates an engine with nothing seen yet.
     *
     * @param sink shows the alerts, required
     * @param permission tells whether posting is allowed, required
     * @param texts the owner alert words, required
     * @param probe tells which order screen is in front, required
     */
    public AlertEngine(@NonNull AlertSink sink, @NonNull PostingPermission permission,
            @NonNull AlertTexts texts, @NonNull ViewingProbe probe) {
        this.sink = Objects.requireNonNull(sink, "sink");
        this.permission = Objects.requireNonNull(permission, "permission");
        this.texts = Objects.requireNonNull(texts, "texts");
        this.probe = Objects.requireNonNull(probe, "probe");
    }

    /** Forgets everything seen, so the next list is a baseline again. Call it when listening stops. */
    public void reset() {
        seenInbox.clear();
        seenOrders.clear();
        inboxBaselined = false;
        queueBaselined = false;
    }

    /**
     * Handles a new version of the buyer's inbox.
     *
     * @param inbox the inbox, newest first as stored, required
     */
    public void onBuyerInbox(@NonNull List<BuyerNotification> inbox) {
        Objects.requireNonNull(inbox, "inbox");
        List<BuyerNotification> fresh = new ArrayList<>();
        for (BuyerNotification item : inbox) {
            boolean firstTime = seenInbox.add(item.getId());
            if (firstTime && inboxBaselined && !item.isRead()) {
                fresh.add(item);
            }
        }
        inboxBaselined = true;
        // Oldest first, so the newest ends up on top of the shade.
        for (int i = fresh.size() - 1; i >= 0; i--) {
            postBuyer(fresh.get(i));
        }
    }

    /**
     * Handles a new version of the owner's order queue.
     *
     * @param queue the app orders of the queue in any order, required
     */
    public void onOwnerQueue(@NonNull List<Order> queue) {
        Objects.requireNonNull(queue, "queue");
        List<Order> fresh = new ArrayList<>();
        for (Order order : queue) {
            boolean firstTime = seenOrders.add(order.getId());
            if (firstTime && queueBaselined && order.getStatus() == OrderStatus.PENDING) {
                fresh.add(order);
            }
        }
        queueBaselined = true;
        fresh.sort((a, b) -> a.getCreatedAt().compareTo(b.getCreatedAt()));
        for (Order order : fresh) {
            postOwner(order);
        }
    }

    private void postBuyer(BuyerNotification item) {
        String orderId = item.getOrderId();
        if (!permission.canPost() || (orderId != null && probe.isViewingOrder(orderId))) {
            return;
        }
        // A notification without an order has no tracking screen to open; a tap then just opens the app.
        sink.post(new AlertMessage(NotificationChannelId.ORDERS, AlertTarget.BUYER_TRACKING, orderId,
                item.getTitle(), item.getBody(), ("inbox:" + item.getId()).hashCode()));
    }

    private void postOwner(Order order) {
        if (!permission.canPost()) {
            return;
        }
        String items = SaleItemSummary.of(order.getLines());
        String hours = SlotHours.of(order.getSlotStart(), order.getSlotEnd());
        String body = SlotHours.body(items, texts.fulfilmentLabel(order.getFulfilment()), hours);
        sink.post(new AlertMessage(NotificationChannelId.ORDERS, AlertTarget.OWNER_ORDERS, order.getId(),
                texts.newOrderTitle(order.getNumber().getValue()), body, OrderNotificationIds.forOwnerOrder(order.getId())));
    }
}
