package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;

import java.time.Instant;
import java.util.Objects;

/**
 * The buyer-facing message for one status change, as plain data (a {@link NoticeKind} plus the
 * values the words need). It carries no text: a {@link NoticeTexts} turns it into a title and body
 * from string resources, and {@link #toNotification} wraps that into a {@link BuyerNotification}
 * ready to be written to {@code users/{buyerUid}/notifications}.
 *
 * <p>Use {@link #of(Order)} with the order <em>after</em> the change. Statuses the buyer does not
 * need a message for (PENDING, CANCELLED) give null.
 */
public final class StatusNotice {

    private final NoticeKind kind;
    private final String orderId;
    private final String orderNumber;
    private final String riderNote;
    private final DeclineReason declineReason;
    private final String declineNote;
    private final boolean refundedDemo;

    private StatusNotice(NoticeKind kind, Order order) {
        this.kind = kind;
        this.orderId = order.getId();
        this.orderNumber = order.getNumber().getValue();
        this.riderNote = kind == NoticeKind.OUT_FOR_DELIVERY ? order.getRiderNote() : null;
        this.declineReason = kind == NoticeKind.DECLINED ? order.getDeclineReason() : null;
        this.declineNote = kind == NoticeKind.DECLINED ? order.getDeclineNote() : null;
        this.refundedDemo = kind == NoticeKind.DECLINED && order.isRefundedDemo();
    }

    /**
     * Works out the message for the order's current status.
     *
     * @param after the order as saved after the change, required (its buyer-visible status decides the
     *        kind)
     * @return the notice, or null when this status needs no message (PENDING, CANCELLED)
     */
    @Nullable
    public static StatusNotice of(@NonNull Order after) {
        Objects.requireNonNull(after, "after");
        NoticeKind kind = kindOf(after);
        return kind == null ? null : new StatusNotice(kind, after);
    }

    @Nullable
    private static NoticeKind kindOf(Order order) {
        switch (order.getStatus()) {
            case ACCEPTED:
                return NoticeKind.ACCEPTED;
            case PREPARING:
                return NoticeKind.PREPARING;
            case OUT_FOR_DELIVERY:
                return NoticeKind.OUT_FOR_DELIVERY;
            case READY_FOR_PICKUP:
                return NoticeKind.READY_FOR_PICKUP;
            case COMPLETED:
                return order.getFulfilment() == Fulfilment.PICKUP
                        ? NoticeKind.COMPLETED_PICKED_UP : NoticeKind.COMPLETED_DELIVERED;
            case DECLINED:
                return NoticeKind.DECLINED;
            case VOIDED:
                return NoticeKind.VOIDED;
            default:
                return null;
        }
    }

    /**
     * Builds the inbox entry: asks the texts for the title and body.
     *
     * @param texts the words, required
     * @param at when the status changed, required
     * @return an unread notification with id {@link BuyerNotification#NEW_ID}, linked to the order
     */
    @NonNull
    public BuyerNotification toNotification(@NonNull NoticeTexts texts, @NonNull Instant at) {
        Objects.requireNonNull(texts, "texts");
        return BuyerNotification.forOrder(texts.title(this), texts.body(this), orderId, at);
    }

    /**
     * Returns which message this is.
     *
     * @return the kind
     */
    @NonNull
    public NoticeKind getKind() {
        return kind;
    }

    /**
     * Returns the order id.
     *
     * @return the id the notification links to
     */
    @NonNull
    public String getOrderId() {
        return orderId;
    }

    /**
     * Returns the order number for the body text.
     *
     * @return for example {@code WR-0042}
     */
    @NonNull
    public String getOrderNumber() {
        return orderNumber;
    }

    /**
     * Returns the rider note, only for OUT_FOR_DELIVERY.
     *
     * @return the note, or null when there is none
     */
    @Nullable
    public String getRiderNote() {
        return riderNote;
    }

    /**
     * Returns the decline reason, only for DECLINED.
     *
     * @return the reason, or null (also for an older declined order without one)
     */
    @Nullable
    public DeclineReason getDeclineReason() {
        return declineReason;
    }

    /**
     * Returns the decline note, only for DECLINED.
     *
     * @return the note (may be empty), or null
     */
    @Nullable
    public String getDeclineNote() {
        return declineNote;
    }

    /**
     * Tells whether the texts should say the demo payment is refunded, only for DECLINED.
     *
     * @return true for a declined order that was paid with a demo e-wallet
     */
    public boolean isRefundedDemo() {
        return refundedDemo;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof StatusNotice)) {
            return false;
        }
        StatusNotice other = (StatusNotice) o;
        return kind == other.kind && orderId.equals(other.orderId) && orderNumber.equals(other.orderNumber)
                && Objects.equals(riderNote, other.riderNote) && declineReason == other.declineReason
                && Objects.equals(declineNote, other.declineNote) && refundedDemo == other.refundedDemo;
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, orderId, orderNumber, riderNote, declineReason, declineNote, refundedDemo);
    }

    @Override
    public String toString() {
        return "StatusNotice{" + kind + " " + orderNumber + '}';
    }
}
