package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.BuyerNotification;
import com.h2ok.prannsss.app.domain.model.DeclineReason;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.Order;
import com.h2ok.prannsss.app.domain.model.TimeRange;
import com.h2ok.prannsss.app.domain.schedule.OccurrenceSkip;
import com.h2ok.prannsss.app.domain.schedule.SkipReason;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

/**
 * The buyer-facing message for one status change, as plain data (a {@link NoticeKind} plus the
 * values the words need). It carries no text: a {@link NoticeTexts} turns it into a title and body
 * from string resources, and {@link #toNotification} wraps that into a {@link BuyerNotification}
 * ready to be written to {@code users/{buyerUid}/notifications}.
 *
 * <p>Use {@link #of(Order)} with the order <em>after</em> the change. Statuses the buyer does not
 * need a message for (PENDING, CANCELLED) give null. Schedule messages (Stage 6) are made explicitly
 * with {@link #booked(Order, boolean)} (when a schedule creates an order) and
 * {@link #skipped(OccurrenceSkip)} (when a delivery is left out).
 */
public final class StatusNotice {

    private final NoticeKind kind;
    private final String orderId;
    private final String orderNumber;
    private final LocalDate date;
    private final String window;
    private final Fulfilment fulfilment;
    private final SkipReason skipReason;
    private final String riderNote;
    private final DeclineReason declineReason;
    private final String declineNote;
    private final boolean refundedDemo;
    private final boolean demoPaid;

    private StatusNotice(NoticeKind kind, Order order) {
        this.kind = kind;
        this.orderId = order.getId();
        this.orderNumber = order.getNumber().getValue();
        boolean scheduled = kind == NoticeKind.BOOKED || kind == NoticeKind.BOOKED_CASH_FALLBACK;
        this.date = scheduled && order.getSlotStart() != null
                ? order.getSlotStart().atZone(SlotRules.STATION_ZONE).toLocalDate() : null;
        this.window = scheduled && order.getSlotStart() != null ? windowOf(order) : null;
        this.fulfilment = order.getFulfilment();
        this.skipReason = null;
        this.riderNote = kind == NoticeKind.OUT_FOR_DELIVERY ? order.getRiderNote() : null;
        this.declineReason = kind == NoticeKind.DECLINED ? order.getDeclineReason() : null;
        this.declineNote = kind == NoticeKind.DECLINED ? order.getDeclineNote() : null;
        this.refundedDemo = kind == NoticeKind.DECLINED && order.isRefundedDemo();
        this.demoPaid = (kind == NoticeKind.COMPLETED_DELIVERED || kind == NoticeKind.COMPLETED_PICKED_UP)
                && order.getPaymentMethod().isDemo();
    }

    private StatusNotice(OccurrenceSkip skip) {
        this.kind = NoticeKind.SKIPPED;
        this.orderId = null;
        this.orderNumber = null;
        this.date = skip.getDate();
        this.window = skip.getSchedule().getSlot().display();
        this.fulfilment = skip.getSchedule().getFulfilment();
        this.skipReason = skip.getReason();
        this.riderNote = null;
        this.declineReason = null;
        this.declineNote = null;
        this.refundedDemo = false;
        this.demoPaid = false;
    }

    private StatusNotice(StatusNotice other, String orderNumber) {
        this.kind = other.kind;
        this.orderId = other.orderId;
        this.orderNumber = orderNumber;
        this.date = other.date;
        this.window = other.window;
        this.fulfilment = other.fulfilment;
        this.skipReason = other.skipReason;
        this.riderNote = other.riderNote;
        this.declineReason = other.declineReason;
        this.declineNote = other.declineNote;
        this.refundedDemo = other.refundedDemo;
        this.demoPaid = other.demoPaid;
    }

    private static String windowOf(Order order) {
        LocalTime start = order.getSlotStart().atZone(SlotRules.STATION_ZONE).toLocalTime();
        LocalTime end = order.getSlotEnd().atZone(SlotRules.STATION_ZONE).toLocalTime();
        return new TimeRange(start, end).display();
    }

    /**
     * Makes the "booked" message for an order a schedule just created (Stage 6). Create it from the
     * built order, then call {@link #withOrderNumber} once the repository has assigned the real
     * {@code WR-} number.
     *
     * @param order the SCHEDULE order, required
     * @param cashFallback true when the schedule was on utang but the order was made cash on
     *        delivery because the limit is used up
     * @return a BOOKED or BOOKED_CASH_FALLBACK notice carrying the delivery date and window
     * @throws IllegalArgumentException if the order is not a SCHEDULE order
     */
    @NonNull
    public static StatusNotice booked(@NonNull Order order, boolean cashFallback) {
        Objects.requireNonNull(order, "order");
        if (!order.isScheduled()) {
            throw new IllegalArgumentException("Only a schedule order can be booked: " + order.getId());
        }
        return new StatusNotice(cashFallback ? NoticeKind.BOOKED_CASH_FALLBACK : NoticeKind.BOOKED, order);
    }

    /**
     * Makes the message for a delivery that was left out. It has no order, so
     * {@link #getOrderId()} and {@link #getOrderNumber()} are null.
     *
     * @param skip the skipped delivery, required
     * @return a SKIPPED notice with the date, window, fulfilment and reason
     */
    @NonNull
    public static StatusNotice skipped(@NonNull OccurrenceSkip skip) {
        return new StatusNotice(Objects.requireNonNull(skip, "skip"));
    }

    /**
     * Returns a copy with another order number, for when the repository assigns the real number in
     * its transaction after the notice was made.
     *
     * @param number the number text, for example {@code WR-0042}, required
     * @return a new notice
     */
    @NonNull
    public StatusNotice withOrderNumber(@NonNull String number) {
        return new StatusNotice(this, Objects.requireNonNull(number, "number"));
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
     *         (SKIPPED notices have no order, so they link to nothing)
     */
    @NonNull
    public BuyerNotification toNotification(@NonNull NoticeTexts texts, @NonNull Instant at) {
        Objects.requireNonNull(texts, "texts");
        if (orderId == null) {
            return BuyerNotification.restore(BuyerNotification.NEW_ID, texts.title(this), texts.body(this), null,
                    false, Objects.requireNonNull(at, "at"));
        }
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
     * @return the id the notification links to, or null for SKIPPED
     */
    @Nullable
    public String getOrderId() {
        return orderId;
    }

    /**
     * Returns the order number for the body text.
     *
     * @return for example {@code WR-0042}, or null for SKIPPED
     */
    @Nullable
    public String getOrderNumber() {
        return orderNumber;
    }

    /**
     * Returns the delivery date, for BOOKED, BOOKED_CASH_FALLBACK and SKIPPED.
     *
     * @return the date in the station's zone, or null for the other kinds
     */
    @Nullable
    public LocalDate getDate() {
        return date;
    }

    /**
     * Returns the weekday of the delivery date, for the title "Your Thursday delivery is booked".
     *
     * @return the weekday, or null when there is no date
     */
    @Nullable
    public DayOfWeek getWeekday() {
        return date == null ? null : date.getDayOfWeek();
    }

    /**
     * Returns the time window text, for BOOKED, BOOKED_CASH_FALLBACK and SKIPPED.
     *
     * @return for example {@code 10:00–12:00}, or null for the other kinds
     */
    @Nullable
    public String getWindow() {
        return window;
    }

    /**
     * Returns the fulfilment, so the words can say "delivery" or "Fetch &amp; Refill".
     *
     * @return the fulfilment
     */
    @NonNull
    public Fulfilment getFulfilment() {
        return fulfilment;
    }

    /**
     * Returns why a delivery was left out, only for SKIPPED.
     *
     * @return the reason, or null for the other kinds
     */
    @Nullable
    public SkipReason getSkipReason() {
        return skipReason;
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

    /**
     * Tells whether the texts should say the demo e-wallet payment went through, only for the
     * COMPLETED kinds of a GCash or Maya order.
     *
     * @return true for a completed demo e-wallet order
     */
    public boolean isDemoPaid() {
        return demoPaid;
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
        return kind == other.kind && Objects.equals(orderId, other.orderId)
                && Objects.equals(orderNumber, other.orderNumber) && Objects.equals(date, other.date)
                && Objects.equals(window, other.window) && fulfilment == other.fulfilment
                && skipReason == other.skipReason && Objects.equals(riderNote, other.riderNote) && declineReason == other.declineReason
                && Objects.equals(declineNote, other.declineNote) && refundedDemo == other.refundedDemo
                && demoPaid == other.demoPaid;
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, orderId, orderNumber, date, window, fulfilment, skipReason, riderNote,
                declineReason, declineNote, refundedDemo, demoPaid);
    }

    @Override
    public String toString() {
        return "StatusNotice{" + kind + " " + orderNumber + '}';
    }
}
