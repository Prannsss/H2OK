package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.ChangeCalculator;
import com.h2ok.prannsss.app.domain.order.OrderTransitions;
import com.h2ok.prannsss.app.domain.schedule.ScheduledOrderIds;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * An order or a counter sale. Immutable; every rule is checked when it is built, so an invalid
 * order cannot exist. Create with {@link Builder}; change with {@link #voided}, {@link #withNumber}
 * or {@link #withId}, which return new orders.
 *
 * <p>Money is {@code long} centavos. {@link #getStockUsed()} records the exact stock the sale
 * deducted, so a later void reverses exactly that even if a recipe has since changed.
 *
 * <p><b>App orders</b> ({@link Channel#APP}) are placed by a buyer. They carry the buyer's uid, the
 * delivery and fetch fees, the deposit for borrowed gallons, the chosen time slot and an address
 * snapshot. They start PENDING and may become CANCELLED through {@link #cancelled}. Invariants:
 * {@code total == subtotal + deliveryFee + fetchFee + deposit}; DELIVERY and FETCH_REFILL need an
 * address and a slot; PICKUP has no address and an optional slot; a PENDING order is UNPAID, or PAID
 * only with a demo e-wallet (GCash/Maya, with its reference). Utang app orders stay UNPAID with
 * method UTANG until the owner completes them.
 *
 * <p><b>Schedule orders</b> ({@link Channel#SCHEDULE}) are created by a repeating schedule. They follow
 * every app-order rule and handling flow, and add: a {@link #getScheduleId() schedule id} (present
 * exactly for this channel), the fixed id {@code sched_{scheduleId}_{yyyyMMdd}}, DELIVERY or
 * FETCH_REFILL only, and no borrowed gallons or deposit.
 */
public final class Order {

    /** Id of an order that has not been saved yet; the repository replaces it with a real id. */
    public static final String NEW_ID = "new";

    /** Longest allowed rider note, in characters. */
    public static final int MAX_RIDER_NOTE_LENGTH = 120;

    private final String id;
    private final OrderNumber number;
    private final Channel channel;
    private final Fulfilment fulfilment;
    private final OrderStatus status;
    private final PaymentStatus paymentStatus;
    private final PaymentMethod paymentMethod;
    private final String paymentRef;
    private final Long cashReceivedCentavos;
    private final Long changeCentavos;
    private final List<OrderLine> lines;
    private final long subtotalCentavos;
    private final long totalCentavos;
    private final String customerId;
    private final String customerName;
    private final Instant createdAt;
    private final VoidReason voidReason;
    private final String voidNote;
    private final Instant voidedAt;
    private final List<StatusChange> statusHistory;
    private final Map<String, Quantity> stockUsed;
    private final String buyerUid;
    private final long deliveryFeeCentavos;
    private final long fetchFeeCentavos;
    private final long depositCentavos;
    private final int borrowedGallons;
    private final Instant slotStart;
    private final Instant slotEnd;
    private final Address deliveryAddress;
    private final Instant cancelledAt;
    private final DeclineReason declineReason;
    private final String declineNote;
    private final String riderNote;
    private final String scheduleId;
    private final Instant completedAt;
    private final Instant eventAt;

    private Order(Builder b) {
        this.id = ModelValidation.id(b.id, "id");
        this.number = Objects.requireNonNull(b.number, "number");
        this.channel = Objects.requireNonNull(b.channel, "channel");
        this.fulfilment = Objects.requireNonNull(b.fulfilment, "fulfilment");
        this.status = Objects.requireNonNull(b.status, "status");
        this.paymentStatus = Objects.requireNonNull(b.paymentStatus, "paymentStatus");
        this.paymentMethod = Objects.requireNonNull(b.paymentMethod, "paymentMethod");
        this.paymentRef = b.paymentRef;
        this.cashReceivedCentavos = b.cashReceivedCentavos;
        this.changeCentavos = b.changeCentavos;
        this.lines = List.copyOf(Objects.requireNonNull(b.lines, "lines"));
        this.subtotalCentavos = b.subtotalCentavos;
        this.totalCentavos = b.totalCentavos;
        this.customerId = b.customerId;
        this.customerName = b.customerName;
        this.createdAt = Objects.requireNonNull(b.createdAt, "createdAt");
        this.voidReason = b.voidReason;
        this.voidNote = b.voidNote;
        this.voidedAt = b.voidedAt;
        this.statusHistory = List.copyOf(Objects.requireNonNull(b.statusHistory, "statusHistory"));
        this.stockUsed = Collections.unmodifiableMap(new TreeMap<>(
                Objects.requireNonNull(b.stockUsed, "stockUsed")));
        this.buyerUid = b.buyerUid;
        this.deliveryFeeCentavos = b.deliveryFeeCentavos;
        this.fetchFeeCentavos = b.fetchFeeCentavos;
        this.depositCentavos = b.depositCentavos;
        this.borrowedGallons = b.borrowedGallons;
        this.slotStart = b.slotStart;
        this.slotEnd = b.slotEnd;
        this.deliveryAddress = b.deliveryAddress == null ? null
                : b.deliveryAddress.toBuilder().id(null).isDefault(false).build();
        this.cancelledAt = b.cancelledAt;
        this.declineReason = b.declineReason;
        this.declineNote = b.declineNote;
        this.riderNote = b.riderNote == null || b.riderNote.isBlank() ? null : b.riderNote.trim();
        this.scheduleId = b.scheduleId == null || b.scheduleId.isBlank() ? null : b.scheduleId.trim();
        this.completedAt = b.completedAt;
        this.eventAt = b.eventAt;
        validate();
    }

    private void validate() {
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("an order needs at least one line");
        }
        long sum = 0L;
        for (OrderLine line : lines) {
            sum = Math.addExact(sum, line.getLineTotalCentavos());
        }
        if (sum != subtotalCentavos) {
            throw new IllegalArgumentException("subtotal " + subtotalCentavos + " does not match lines " + sum);
        }
        if (deliveryFeeCentavos < 0 || fetchFeeCentavos < 0 || depositCentavos < 0 || borrowedGallons < 0) {
            throw new IllegalArgumentException("fees, deposit and borrowed gallons must not be negative");
        }
        long expectedTotal = Math.addExact(Math.addExact(subtotalCentavos, deliveryFeeCentavos),
                Math.addExact(fetchFeeCentavos, depositCentavos));
        if (totalCentavos != expectedTotal) {
            throw new IllegalArgumentException("total " + totalCentavos
                    + " must equal subtotal + fees + deposit " + expectedTotal);
        }
        validateAppFields();
        if (status == OrderStatus.COMPLETED
                && (paymentStatus == PaymentStatus.UNPAID || paymentStatus == PaymentStatus.PROCESSING)) {
            throw new IllegalArgumentException("a COMPLETED order must be PAID or ON_CREDIT");
        }
        validateHeldPayment();
        if (paymentMethod == PaymentMethod.UTANG && paymentStatus == PaymentStatus.PAID) {
            throw new IllegalArgumentException("an utang order cannot be PAID");
        }
        if (paymentStatus == PaymentStatus.ON_CREDIT
                && (paymentMethod != PaymentMethod.UTANG || customerId == null)) {
            throw new IllegalArgumentException("ON_CREDIT needs the UTANG method and a customer");
        }
        if (paymentMethod.isDemo() != (paymentRef != null)) {
            throw new IllegalArgumentException("a payment reference is required for GCash/Maya and only for them");
        }
        if ((cashReceivedCentavos == null) != (changeCentavos == null)) {
            throw new IllegalArgumentException("cash received and change go together");
        }
        if (cashReceivedCentavos != null) {
            if (paymentMethod != PaymentMethod.CASH) {
                throw new IllegalArgumentException("only a cash payment has cash received");
            }
            if (changeCentavos < 0 || cashReceivedCentavos - changeCentavos != totalCentavos) {
                throw new IllegalArgumentException("cash received minus change must equal the total");
            }
        }
        boolean voided = status == OrderStatus.VOIDED;
        if (voided != (voidReason != null) || voided != (voidedAt != null) || voided != (voidNote != null)) {
            throw new IllegalArgumentException("void reason, note and time are required exactly when VOIDED");
        }
        if (voidReason != null && voidReason.requiresNote() && voidNote.isBlank()) {
            throw new IllegalArgumentException("void reason " + voidReason + " needs a note");
        }
        for (Map.Entry<String, Quantity> e : stockUsed.entrySet()) {
            if (!e.getValue().isPositive()) {
                throw new IllegalArgumentException("stock used must be above zero: " + e.getKey());
            }
        }
        validateHandling();
    }

    private void validateHandling() {
        if ((declineReason == null) != (declineNote == null)) {
            throw new IllegalArgumentException("decline reason and note go together");
        }
        if (declineReason != null && status != OrderStatus.DECLINED) {
            throw new IllegalArgumentException("a decline reason needs the DECLINED status");
        }
        if (declineReason != null && declineReason.requiresNote() && declineNote.isBlank()) {
            throw new IllegalArgumentException("decline reason " + declineReason + " needs a note");
        }
        if (riderNote != null) {
            if (riderNote.length() > MAX_RIDER_NOTE_LENGTH) {
                throw new IllegalArgumentException("rider note must be at most " + MAX_RIDER_NOTE_LENGTH
                        + " characters");
            }
            if (channel == Channel.WALK_IN) {
                throw new IllegalArgumentException("a walk-in sale has no rider note");
            }
        }
    }

    private void validateAppFields() {
        validateScheduleFields();
        if (deliveryFeeCentavos > 0 && fulfilment != Fulfilment.DELIVERY) {
            throw new IllegalArgumentException("a delivery fee needs DELIVERY fulfilment");
        }
        if (fetchFeeCentavos > 0 && fulfilment != Fulfilment.FETCH_REFILL) {
            throw new IllegalArgumentException("a fetch fee needs FETCH_REFILL fulfilment");
        }
        if (depositCentavos > 0 && borrowedGallons == 0) {
            throw new IllegalArgumentException("a deposit needs borrowed gallons");
        }
        if ((slotStart == null) != (slotEnd == null)) {
            throw new IllegalArgumentException("slot start and end go together");
        }
        if (slotStart != null && !slotEnd.isAfter(slotStart)) {
            throw new IllegalArgumentException("slot end must be after slot start");
        }
        if (fulfilment == Fulfilment.PICKUP) {
            if (deliveryAddress != null) {
                throw new IllegalArgumentException("a pickup order has no delivery address");
            }
        } else if (deliveryAddress == null || slotStart == null) {
            throw new IllegalArgumentException(fulfilment + " needs an address and a time slot");
        }
        boolean cancelled = status == OrderStatus.CANCELLED;
        if (cancelled != (cancelledAt != null)) {
            throw new IllegalArgumentException("cancelled time is required exactly when CANCELLED");
        }
        if (channel == Channel.WALK_IN) {
            if (buyerUid != null || deliveryAddress != null || slotStart != null || deliveryFeeCentavos > 0
                    || fetchFeeCentavos > 0) {
                throw new IllegalArgumentException("a walk-in sale has no buyer, address, slot or fees");
            }
            if (borrowedGallons > 0 && (customerId == null || customerId.isBlank())) {
                throw new IllegalArgumentException("borrowed gallons need a customer");
            }
            if (cancelled) {
                throw new IllegalArgumentException("a walk-in sale cannot be " + status);
            }
            return;
        }
        if (buyerUid == null || buyerUid.isBlank()) {
            throw new IllegalArgumentException("an app order needs the buyer uid");
        }
        if (customerId == null) {
            throw new IllegalArgumentException("an app order needs a customer");
        }
        if (status == OrderStatus.PENDING) {
            if (paymentStatus == PaymentStatus.ON_CREDIT) {
                throw new IllegalArgumentException("a PENDING order is not on credit yet");
            }
            if (paymentStatus == PaymentStatus.PAID && !paymentMethod.isDemo()) {
                throw new IllegalArgumentException("a PENDING order can only be PAID with a demo e-wallet");
            }
            if (paymentStatus == PaymentStatus.UNPAID && paymentMethod.isDemo()) {
                throw new IllegalArgumentException("a demo e-wallet order is PAID or PROCESSING when it is placed");
            }
            if (paymentStatus == PaymentStatus.REFUNDED) {
                throw new IllegalArgumentException("a PENDING order cannot be refunded");
            }
        }
    }

    private void validateHeldPayment() {
        boolean processing = paymentStatus == PaymentStatus.PROCESSING;
        boolean refunded = paymentStatus == PaymentStatus.REFUNDED;
        if (!processing && !refunded) {
            return;
        }
        if (!paymentMethod.isDemo()) {
            throw new IllegalArgumentException(paymentStatus + " is only for GCash/Maya orders");
        }
        if (channel == Channel.WALK_IN) {
            throw new IllegalArgumentException("a walk-in sale has no held payment");
        }
        boolean ended = status == OrderStatus.CANCELLED || status == OrderStatus.DECLINED;
        if (processing && (ended || status == OrderStatus.COMPLETED || status == OrderStatus.VOIDED)) {
            throw new IllegalArgumentException("a PROCESSING payment needs an order that is not finished: " + status);
        }
        if (refunded && !ended) {
            throw new IllegalArgumentException("a REFUNDED payment needs a CANCELLED or DECLINED order: " + status);
        }
    }

    private void validateScheduleFields() {
        if ((channel == Channel.SCHEDULE) != (scheduleId != null)) {
            throw new IllegalArgumentException("a schedule id is required exactly for SCHEDULE orders");
        }
        if (channel != Channel.SCHEDULE) {
            return;
        }
        if (!id.startsWith(ScheduledOrderIds.idPrefix(scheduleId))) {
            throw new IllegalArgumentException("a schedule order id must be sched_{scheduleId}_{yyyyMMdd}: " + id);
        }
        if (fulfilment == Fulfilment.PICKUP) {
            throw new IllegalArgumentException("a schedule order is DELIVERY or FETCH_REFILL, not PICKUP");
        }
        if (depositCentavos > 0 || borrowedGallons > 0) {
            throw new IllegalArgumentException("a schedule order has no borrowed gallons or deposit");
        }
    }

    /**
     * Cancels this order. Only a PENDING order can be cancelled; the buyer cannot cancel once the
     * owner has accepted it. A PAID demo e-wallet order stays PAID and then reads as
     * {@link #isRefundedDemo() refunded (demo)}; a PROCESSING (held) demo payment is released and
     * becomes REFUNDED.
     *
     * @param at when it was cancelled, required
     * @return the cancelled order, with a CANCELLED history entry and {@link #getCancelledAt()} set
     * @throws IllegalStateException if this order is not PENDING
     */
    @NonNull
    public Order cancelled(@NonNull Instant at) {
        Objects.requireNonNull(at, "at");
        if (status != OrderStatus.PENDING) {
            throw new IllegalStateException("Only a PENDING order can be cancelled, but it is " + status);
        }
        List<StatusChange> history = new ArrayList<>(statusHistory);
        history.add(new StatusChange(OrderStatus.CANCELLED, at));
        return toBuilder().status(OrderStatus.CANCELLED).cancelledAt(at).statusHistory(history)
                .paymentStatus(releasedPayment()).build();
    }

    /**
     * Tells whether the buyer can still cancel.
     *
     * @return true while the status is PENDING
     */
    public boolean isCancellable() {
        return status == OrderStatus.PENDING;
    }

    /**
     * Tells whether a demo e-wallet payment should show as "Refunded (demo)": the payment is a demo
     * one, it was PAID, and the order ended CANCELLED or DECLINED. No real money moves.
     *
     * @return true when the receipt should say refunded (demo)
     */
    public boolean isRefundedDemo() {
        return paymentMethod.isDemo() && (paymentStatus == PaymentStatus.REFUNDED
                || (paymentStatus == PaymentStatus.PAID
                        && (status == OrderStatus.CANCELLED || status == OrderStatus.DECLINED)));
    }

    /**
     * Returns a copy with another id, used after the order is saved.
     *
     * @param value the id, required, not blank
     * @return a new order
     */
    @NonNull
    public Order withId(@NonNull String value) {
        return toBuilder().id(value).build();
    }

    /**
     * Returns a copy with another number, used when a real number replaces a pending one.
     *
     * @param value the number, required
     * @return a new order
     */
    @NonNull
    public Order withNumber(@NonNull OrderNumber value) {
        return toBuilder().number(value).build();
    }

    /**
     * Voids this order. The original is unchanged; the new order is VOIDED with the reason, note and
     * time, and its status history gains a VOIDED entry. Stock and utang reversal is computed by
     * {@code SaleReversal}.
     *
     * @param reason why, required
     * @param note a free-text note, required when the reason is {@link VoidReason#OTHER}; may be
     *        null or empty otherwise; at most 200 characters
     * @param at when it was voided, required
     * @return the voided order
     * @throws IllegalStateException if this order is not COMPLETED
     * @throws IllegalArgumentException if the reason needs a note and none was given
     */
    @NonNull
    public Order voided(@NonNull VoidReason reason, @Nullable String note, @NonNull Instant at) {
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(at, "at");
        if (status != OrderStatus.COMPLETED) {
            throw new IllegalStateException("Only a COMPLETED order can be voided, but it is " + status);
        }
        String cleanNote = ModelValidation.note(note == null ? "" : note);
        if (reason.requiresNote() && cleanNote.isEmpty()) {
            throw new IllegalArgumentException("A note is required when the reason is " + reason);
        }
        List<StatusChange> history = new ArrayList<>(statusHistory);
        history.add(new StatusChange(OrderStatus.VOIDED, at));
        return toBuilder().status(OrderStatus.VOIDED).voidReason(reason).voidNote(cleanNote)
                .voidedAt(at).statusHistory(history).build();
    }

    /**
     * Moves an app order one step along the owner's path: ACCEPTED, PREPARING, then OUT_FOR_DELIVERY
     * (delivery, Fetch &amp; Refill) or READY_FOR_PICKUP (pickup). The step must be allowed by
     * {@link OrderTransitions}. Declining, completing and voiding have their own methods because
     * they need extra input. The new status is added to the history.
     *
     * @param next the next status, required
     * @param at when, required
     * @return the advanced order
     * @throws IllegalStateException if the owner cannot move this order to {@code next}, or
     *         {@code next} needs more input (COMPLETED, DECLINED, VOIDED)
     */
    @NonNull
    public Order advanced(@NonNull OrderStatus next, @NonNull Instant at) {
        Objects.requireNonNull(next, "next");
        Objects.requireNonNull(at, "at");
        if (!OrderTransitions.isSimpleStep(next)) {
            throw new IllegalStateException(next + " needs more input; use declined(), completed() or voided()");
        }
        requireOwnerMove(next);
        return toBuilder().status(next).statusHistory(historyWith(next, at)).build();
    }

    /**
     * Declines this PENDING app order with a reason.
     *
     * @param reason why, required
     * @param note a note, required for {@link DeclineReason#OTHER}, otherwise optional; at most 200
     *        characters
     * @param at when, required
     * @return the DECLINED order with a DECLINED history entry
     * @throws IllegalStateException if the owner cannot decline this order (not a PENDING app order)
     * @throws IllegalArgumentException if the reason needs a note and none was given
     */
    @NonNull
    public Order declined(@NonNull DeclineReason reason, @Nullable String note, @NonNull Instant at) {
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(at, "at");
        requireOwnerMove(OrderStatus.DECLINED);
        String cleanNote = ModelValidation.note(note == null ? "" : note);
        if (reason.requiresNote() && cleanNote.isEmpty()) {
            throw new IllegalArgumentException("A note is required when the reason is " + reason);
        }
        return toBuilder().status(OrderStatus.DECLINED).declineReason(reason).declineNote(cleanNote)
                .statusHistory(historyWith(OrderStatus.DECLINED, at)).paymentStatus(releasedPayment()).build();
    }

    /**
     * Returns a copy with another rider note (for example "Kuya Jun, blue motorbike") that the buyer
     * sees. A blank note clears it. Allowed while a delivered order is ACCEPTED, PREPARING or
     * OUT_FOR_DELIVERY (see {@link OrderTransitions#canEditRiderNote}).
     *
     * @param note the note, required (may be blank to clear), at most {@value #MAX_RIDER_NOTE_LENGTH}
     *        characters after trimming
     * @return a new order
     * @throws IllegalStateException if the order cannot take a rider note now
     * @throws IllegalArgumentException if the note is too long
     */
    @NonNull
    public Order withRiderNote(@NonNull String note) {
        Objects.requireNonNull(note, "note");
        if (!OrderTransitions.canEditRiderNote(this)) {
            throw new IllegalStateException("A rider note cannot be set on this order (" + channel + " "
                    + fulfilment + " " + status + ")");
        }
        return toBuilder().riderNote(note).build();
    }

    /**
     * Completes this app order once it is out for delivery or ready for pickup, and settles the
     * payment. Cash gives PAID (with cash received and change when the cash is given); utang gives
     * ON_CREDIT with method UTANG; an order already paid with a demo e-wallet stays PAID, and a held (PROCESSING) demo payment
     * is taken and becomes PAID (use {@link Settlement#alreadyPaid()} for both). The stock
     * the sale used is not set here; {@code CompletionBuilder} adds it.
     *
     * @param settlement how the payment is settled, required
     * @param at when, required
     * @return the COMPLETED order with a COMPLETED history entry
     * @throws IllegalStateException if the owner cannot complete this order now
     * @throws IllegalArgumentException if the settlement does not fit the order (a demo order only
     *         takes {@link Settlement#alreadyPaid()}, an unpaid one never does)
     * @throws ChangeCalculator.InsufficientCashException if the cash is below the total
     */
    @NonNull
    public Order completed(@NonNull Settlement settlement, @NonNull Instant at) {
        Objects.requireNonNull(settlement, "settlement");
        Objects.requireNonNull(at, "at");
        requireOwnerMove(OrderStatus.COMPLETED);
        Builder b = toBuilder().status(OrderStatus.COMPLETED).statusHistory(historyWith(OrderStatus.COMPLETED, at))
                .completedAt(at);
        switch (settlement.getKind()) {
            case ALREADY_PAID:
                if (!paymentMethod.isDemo()
                        || (paymentStatus != PaymentStatus.PAID && paymentStatus != PaymentStatus.PROCESSING)) {
                    throw new IllegalArgumentException("Only a paid or held demo e-wallet payment can be taken");
                }
                b.paymentStatus(PaymentStatus.PAID);
                break;
            case CASH:
                requireUnpaid(settlement);
                b.paymentMethod(PaymentMethod.CASH).paymentStatus(PaymentStatus.PAID);
                Long received = settlement.getCashReceivedCentavos();
                if (received != null) {
                    b.cash(received, ChangeCalculator.change(totalCentavos, received));
                } else {
                    b.cash(null, null);
                }
                break;
            case UTANG:
                requireUnpaid(settlement);
                b.paymentMethod(PaymentMethod.UTANG).paymentStatus(PaymentStatus.ON_CREDIT).cash(null, null);
                break;
            default:
                throw new IllegalArgumentException("Unknown settlement " + settlement);
        }
        return b.build();
    }

    /** A held (PROCESSING) demo payment is released when the order ends without completing. */
    private PaymentStatus releasedPayment() {
        return paymentStatus == PaymentStatus.PROCESSING ? PaymentStatus.REFUNDED : paymentStatus;
    }

    private void requireUnpaid(Settlement settlement) {
        if (paymentMethod.isDemo() || paymentStatus != PaymentStatus.UNPAID) {
            throw new IllegalArgumentException(settlement.getKind() + " cannot settle a " + paymentMethod
                    + " order that is " + paymentStatus);
        }
    }

    private void requireOwnerMove(OrderStatus next) {
        if (!OrderTransitions.canMove(this, Role.OWNER, next)) {
            throw new IllegalStateException("The owner cannot move a " + fulfilment + " " + channel
                    + " order from " + status + " to " + next);
        }
    }

    private List<StatusChange> historyWith(OrderStatus next, Instant at) {
        List<StatusChange> history = new ArrayList<>(statusHistory);
        history.add(new StatusChange(next, at));
        return history;
    }

    /**
     * Returns a builder pre-filled with this order's values.
     *
     * @return a new builder
     */
    @NonNull
    public Builder toBuilder() {
        return new Builder().id(id).number(number).channel(channel).fulfilment(fulfilment).status(status)
                .paymentStatus(paymentStatus).paymentMethod(paymentMethod).paymentRef(paymentRef)
                .cash(cashReceivedCentavos, changeCentavos).lines(lines).subtotalCentavos(subtotalCentavos)
                .totalCentavos(totalCentavos).customer(customerId, customerName).createdAt(createdAt)
                .voidReason(voidReason).voidNote(voidNote).voidedAt(voidedAt).statusHistory(statusHistory)
                .stockUsed(stockUsed).buyerUid(buyerUid).deliveryFeeCentavos(deliveryFeeCentavos)
                .fetchFeeCentavos(fetchFeeCentavos).depositCentavos(depositCentavos)
                .borrowedGallons(borrowedGallons).slot(slotStart, slotEnd).deliveryAddress(deliveryAddress)
                .cancelledAt(cancelledAt).declineReason(declineReason).declineNote(declineNote)
                .riderNote(riderNote).scheduleId(scheduleId).completedAt(completedAt).eventAt(eventAt);
    }

    /**
     * Returns when the order was completed (the day the sale happened, for reports). Walk-in sales
     * carry their sale time; app and scheduled orders get it when the owner completes them. A
     * voided order keeps it. Orders completed before this field existed have null until backfilled
     * (see {@code CompletedAtBackfill}).
     *
     * @return the instant, or null when never completed or not yet backfilled
     */
    @Nullable
    public Instant getCompletedAt() {
        return completedAt;
    }

    /**
     * Returns the server time of this order's latest event: its creation or its last change of
     * status or payment status. The push worker reads it to know what is new. It is stamped by the
     * server on every such write, so it is null on an order that was just built here, on one whose
     * server time has not come back yet, and on orders older than Stage 8d.
     *
     * @return the instant, or null when unknown
     */
    @Nullable
    public Instant getEventAt() {
        return eventAt;
    }

    /**
     * Returns the schedule that created this order.
     *
     * @return the schedule id for a {@link Channel#SCHEDULE} order, otherwise null
     */
    @Nullable
    public String getScheduleId() {
        return scheduleId;
    }

    /**
     * Tells whether a repeating schedule created this order.
     *
     * @return true for a {@link Channel#SCHEDULE} order
     */
    public boolean isScheduled() {
        return channel == Channel.SCHEDULE;
    }

    /**
     * Returns the document id.
     *
     * @return the id, or {@link #NEW_ID} before the order is saved
     */
    @NonNull
    public String getId() {
        return id;
    }

    /**
     * Returns the order number.
     *
     * @return assigned ({@code WR-0042}) or pending ({@code OFF-XXXXXX})
     */
    @NonNull
    public OrderNumber getNumber() {
        return number;
    }

    /**
     * Returns where the order came from.
     *
     * @return the channel
     */
    @NonNull
    public Channel getChannel() {
        return channel;
    }

    /**
     * Returns how the order is fulfilled.
     *
     * @return the fulfilment
     */
    @NonNull
    public Fulfilment getFulfilment() {
        return fulfilment;
    }

    /**
     * Returns the order status.
     *
     * @return the status
     */
    @NonNull
    public OrderStatus getStatus() {
        return status;
    }

    /**
     * Returns the payment status.
     *
     * @return unpaid, paid or on credit
     */
    @NonNull
    public PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    /**
     * Returns the payment method.
     *
     * @return the method
     */
    @NonNull
    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    /**
     * Returns the demo payment reference.
     *
     * @return for example {@code GC-DEMO-4F7K2Q}, or null when the payment is not a demo e-wallet
     */
    @Nullable
    public String getPaymentRef() {
        return paymentRef;
    }

    /**
     * Tells whether the payment is a demo e-wallet payment (no real money moved).
     *
     * @return true for GCash and Maya
     */
    public boolean isDemoPayment() {
        return paymentMethod.isDemo();
    }

    /**
     * Returns the cash handed over.
     *
     * @return centavos, or null when the payment was not cash
     */
    @Nullable
    public Long getCashReceivedCentavos() {
        return cashReceivedCentavos;
    }

    /**
     * Returns the change given back.
     *
     * @return centavos, or null when the payment was not cash
     */
    @Nullable
    public Long getChangeCentavos() {
        return changeCentavos;
    }

    /**
     * Returns the line snapshots.
     *
     * @return an unmodifiable, non-empty list
     */
    @NonNull
    public List<OrderLine> getLines() {
        return lines;
    }

    /**
     * Returns the sum of the line totals.
     *
     * @return centavos
     */
    public long getSubtotalCentavos() {
        return subtotalCentavos;
    }

    /**
     * Returns the amount due: subtotal plus delivery fee, fetch fee and deposit.
     *
     * @return centavos
     */
    public long getTotalCentavos() {
        return totalCentavos;
    }

    /**
     * Returns the customer id.
     *
     * @return the id, or null for an anonymous walk-in
     */
    @Nullable
    public String getCustomerId() {
        return customerId;
    }

    /**
     * Returns the customer's name as it was at the time of sale.
     *
     * @return the name snapshot, or null for an anonymous walk-in
     */
    @Nullable
    public String getCustomerName() {
        return customerName;
    }

    /**
     * Returns when the order was created.
     *
     * @return the instant
     */
    @NonNull
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns why the order was voided.
     *
     * @return the reason, or null when not voided
     */
    @Nullable
    public VoidReason getVoidReason() {
        return voidReason;
    }

    /**
     * Returns the note given when voiding.
     *
     * @return the note (may be empty), or null when not voided
     */
    @Nullable
    public String getVoidNote() {
        return voidNote;
    }

    /**
     * Returns when the order was voided.
     *
     * @return the instant, or null when not voided
     */
    @Nullable
    public Instant getVoidedAt() {
        return voidedAt;
    }

    /**
     * Returns the status history, oldest first.
     *
     * @return an unmodifiable list
     */
    @NonNull
    public List<StatusChange> getStatusHistory() {
        return statusHistory;
    }

    /**
     * Returns the exact stock this sale deducted, in positive amounts, sorted by item id. A void puts
     * back exactly these amounts, even if a recipe has changed since.
     *
     * @return item id to quantity, unmodifiable, empty for orders that have not deducted stock
     */
    @NonNull
    public Map<String, Quantity> getStockUsed() {
        return stockUsed;
    }

    /**
     * Returns the buyer who placed the order in the app.
     *
     * @return the Firebase uid, or null for a walk-in sale
     */
    @Nullable
    public String getBuyerUid() {
        return buyerUid;
    }

    /**
     * Returns the delivery fee.
     *
     * @return centavos, zero unless DELIVERY
     */
    public long getDeliveryFeeCentavos() {
        return deliveryFeeCentavos;
    }

    /**
     * Returns the Fetch and Refill fee.
     *
     * @return centavos, zero unless FETCH_REFILL
     */
    public long getFetchFeeCentavos() {
        return fetchFeeCentavos;
    }

    /**
     * Returns the deposit charged for borrowed station gallons.
     *
     * @return centavos
     */
    public long getDepositCentavos() {
        return depositCentavos;
    }

    /**
     * Returns how many station gallons the buyer borrows.
     *
     * @return zero or more
     */
    public int getBorrowedGallons() {
        return borrowedGallons;
    }

    /**
     * Returns the start of the chosen time slot.
     *
     * @return the instant, or null when there is no slot (pickup without one, or a walk-in)
     */
    @Nullable
    public Instant getSlotStart() {
        return slotStart;
    }

    /**
     * Returns the end of the chosen time slot.
     *
     * @return the instant, or null when there is no slot
     */
    @Nullable
    public Instant getSlotEnd() {
        return slotEnd;
    }

    /**
     * Returns the delivery address as it was when the order was placed (id and default flag are
     * cleared).
     *
     * @return the snapshot, or null for pickup and walk-in orders
     */
    @Nullable
    public Address getDeliveryAddress() {
        return deliveryAddress;
    }

    /**
     * Returns when the buyer cancelled the order.
     *
     * @return the instant, or null when not cancelled
     */
    @Nullable
    public Instant getCancelledAt() {
        return cancelledAt;
    }

    /**
     * Returns why the owner declined the order.
     *
     * @return the reason, or null when not declined
     */
    @Nullable
    public DeclineReason getDeclineReason() {
        return declineReason;
    }

    /**
     * Returns the note given when declining.
     *
     * @return the note (may be empty), or null when not declined
     */
    @Nullable
    public String getDeclineNote() {
        return declineNote;
    }

    /**
     * Returns the rider note the buyer sees.
     *
     * @return for example "Kuya Jun, blue motorbike", or null when there is none
     */
    @Nullable
    public String getRiderNote() {
        return riderNote;
    }

    /**
     * Tells whether the order still has a temporary {@code OFF-} number.
     *
     * @return true while the number is pending
     */
    public boolean isNumberPending() {
        return number.isPending();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Order)) {
            return false;
        }
        Order other = (Order) o;
        return id.equals(other.id) && number.equals(other.number) && channel == other.channel
                && fulfilment == other.fulfilment && status == other.status
                && paymentStatus == other.paymentStatus && paymentMethod == other.paymentMethod
                && Objects.equals(paymentRef, other.paymentRef)
                && Objects.equals(cashReceivedCentavos, other.cashReceivedCentavos)
                && Objects.equals(changeCentavos, other.changeCentavos) && lines.equals(other.lines)
                && subtotalCentavos == other.subtotalCentavos && totalCentavos == other.totalCentavos
                && Objects.equals(customerId, other.customerId)
                && Objects.equals(customerName, other.customerName) && createdAt.equals(other.createdAt)
                && voidReason == other.voidReason && Objects.equals(voidNote, other.voidNote)
                && Objects.equals(voidedAt, other.voidedAt) && statusHistory.equals(other.statusHistory)
                && stockUsed.equals(other.stockUsed) && Objects.equals(buyerUid, other.buyerUid)
                && deliveryFeeCentavos == other.deliveryFeeCentavos && fetchFeeCentavos == other.fetchFeeCentavos
                && depositCentavos == other.depositCentavos && borrowedGallons == other.borrowedGallons
                && Objects.equals(slotStart, other.slotStart) && Objects.equals(slotEnd, other.slotEnd)
                && Objects.equals(deliveryAddress, other.deliveryAddress)
                && Objects.equals(cancelledAt, other.cancelledAt) && declineReason == other.declineReason
                && Objects.equals(declineNote, other.declineNote) && Objects.equals(riderNote, other.riderNote)
                && Objects.equals(scheduleId, other.scheduleId)
                && Objects.equals(completedAt, other.completedAt) && Objects.equals(eventAt, other.eventAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, number, channel, fulfilment, status, paymentStatus, paymentMethod, paymentRef,
                cashReceivedCentavos, changeCentavos, lines, subtotalCentavos, totalCentavos, customerId,
                customerName, createdAt, voidReason, voidNote, voidedAt, statusHistory, stockUsed, buyerUid,
                deliveryFeeCentavos, fetchFeeCentavos, depositCentavos, borrowedGallons, slotStart, slotEnd,
                deliveryAddress, cancelledAt, declineReason, declineNote, riderNote, scheduleId, completedAt, eventAt);
    }

    @Override
    public String toString() {
        return "Order{" + id + " " + number + " " + channel + " " + status + " " + paymentMethod + " "
                + paymentStatus + (completedAt == null ? "" : " completedAt=" + completedAt)
                + " total=" + totalCentavos + " lines=" + lines.size() + '}';
    }

    /** Collects the values of an {@link Order}; {@link #build()} checks every rule. */
    public static final class Builder {

        private String id = NEW_ID;
        private OrderNumber number;
        private Channel channel;
        private String scheduleId;
        private Fulfilment fulfilment;
        private OrderStatus status;
        private PaymentStatus paymentStatus;
        private PaymentMethod paymentMethod;
        private String paymentRef;
        private Long cashReceivedCentavos;
        private Long changeCentavos;
        private List<OrderLine> lines = List.of();
        private long subtotalCentavos;
        private long totalCentavos;
        private String customerId;
        private String customerName;
        private Instant createdAt;
        private VoidReason voidReason;
        private String voidNote;
        private Instant voidedAt;
        private List<StatusChange> statusHistory = List.of();
        private Map<String, Quantity> stockUsed = Map.of();
        private String buyerUid;
        private long deliveryFeeCentavos;
        private long fetchFeeCentavos;
        private long depositCentavos;
        private int borrowedGallons;
        private Instant slotStart;
        private Instant slotEnd;
        private Address deliveryAddress;
        private Instant cancelledAt;
        private DeclineReason declineReason;
        private String declineNote;
        private String riderNote;
        private Instant completedAt;
        private Instant eventAt;

        /** Creates an empty builder; the id defaults to {@link Order#NEW_ID}. */
        public Builder() {
            // fields set by the fluent methods
        }

        /**
         * Sets the id.
         *
         * @param value the id, {@link Order#NEW_ID} for a new order
         * @return this builder
         */
        @NonNull
        public Builder id(@NonNull String value) {
            this.id = value;
            return this;
        }

        /**
         * Sets the order number.
         *
         * @param value the number, required
         * @return this builder
         */
        @NonNull
        public Builder number(@NonNull OrderNumber value) {
            this.number = value;
            return this;
        }

        /**
         * Sets the channel.
         *
         * @param value the channel, required
         * @return this builder
         */
        @NonNull
        public Builder channel(@NonNull Channel value) {
            this.channel = value;
            return this;
        }

        /**
         * Sets the fulfilment.
         *
         * @param value the fulfilment, required
         * @return this builder
         */
        @NonNull
        public Builder fulfilment(@NonNull Fulfilment value) {
            this.fulfilment = value;
            return this;
        }

        /**
         * Sets the status.
         *
         * @param value the status, required
         * @return this builder
         */
        @NonNull
        public Builder status(@NonNull OrderStatus value) {
            this.status = value;
            return this;
        }

        /**
         * Sets the payment status.
         *
         * @param value the payment status, required
         * @return this builder
         */
        @NonNull
        public Builder paymentStatus(@NonNull PaymentStatus value) {
            this.paymentStatus = value;
            return this;
        }

        /**
         * Sets the payment method.
         *
         * @param value the method, required
         * @return this builder
         */
        @NonNull
        public Builder paymentMethod(@NonNull PaymentMethod value) {
            this.paymentMethod = value;
            return this;
        }

        /**
         * Sets the demo payment reference.
         *
         * @param value the reference, required for GCash/Maya, null otherwise
         * @return this builder
         */
        @NonNull
        public Builder paymentRef(@Nullable String value) {
            this.paymentRef = value;
            return this;
        }

        /**
         * Sets the cash received and the change given.
         *
         * @param cashReceived centavos, or null when not a cash payment
         * @param change centavos, or null when not a cash payment
         * @return this builder
         */
        @NonNull
        public Builder cash(@Nullable Long cashReceived, @Nullable Long change) {
            this.cashReceivedCentavos = cashReceived;
            this.changeCentavos = change;
            return this;
        }

        /**
         * Sets the line snapshots.
         *
         * @param value the lines, required, not empty
         * @return this builder
         */
        @NonNull
        public Builder lines(@NonNull List<OrderLine> value) {
            this.lines = List.copyOf(value);
            return this;
        }

        /**
         * Sets the subtotal, which must equal the sum of the line totals.
         *
         * @param value centavos
         * @return this builder
         */
        @NonNull
        public Builder subtotalCentavos(long value) {
            this.subtotalCentavos = value;
            return this;
        }

        /**
         * Sets the total, which must equal subtotal + delivery fee + fetch fee + deposit.
         *
         * @param value centavos
         * @return this builder
         */
        @NonNull
        public Builder totalCentavos(long value) {
            this.totalCentavos = value;
            return this;
        }

        /**
         * Sets the customer.
         *
         * @param id the customer id, or null for an anonymous walk-in
         * @param name the customer's name now, or null
         * @return this builder
         */
        @NonNull
        public Builder customer(@Nullable String id, @Nullable String name) {
            this.customerId = id;
            this.customerName = name;
            return this;
        }

        /**
         * Sets the creation time.
         *
         * @param value the instant, required
         * @return this builder
         */
        @NonNull
        public Builder createdAt(@NonNull Instant value) {
            this.createdAt = value;
            return this;
        }

        /**
         * Sets the void reason (only for a VOIDED order).
         *
         * @param value the reason, or null
         * @return this builder
         */
        @NonNull
        public Builder voidReason(@Nullable VoidReason value) {
            this.voidReason = value;
            return this;
        }

        /**
         * Sets the void note (only for a VOIDED order).
         *
         * @param value the note, or null
         * @return this builder
         */
        @NonNull
        public Builder voidNote(@Nullable String value) {
            this.voidNote = value;
            return this;
        }

        /**
         * Sets the void time (only for a VOIDED order).
         *
         * @param value the instant, or null
         * @return this builder
         */
        @NonNull
        public Builder voidedAt(@Nullable Instant value) {
            this.voidedAt = value;
            return this;
        }

        /**
         * Sets the status history.
         *
         * @param value the entries, oldest first
         * @return this builder
         */
        @NonNull
        public Builder statusHistory(@NonNull List<StatusChange> value) {
            this.statusHistory = List.copyOf(value);
            return this;
        }

        /**
         * Sets the exact stock the sale deducted.
         *
         * @param value item id to positive quantity
         * @return this builder
         */
        @NonNull
        public Builder stockUsed(@NonNull Map<String, Quantity> value) {
            this.stockUsed = Map.copyOf(value);
            return this;
        }

        /**
         * Sets the buyer (app orders).
         *
         * @param value the Firebase uid, required for APP orders, null for walk-in sales
         * @return this builder
         */
        @NonNull
        public Builder buyerUid(@Nullable String value) {
            this.buyerUid = value;
            return this;
        }

        /**
         * Sets the delivery fee.
         *
         * @param value centavos, zero unless DELIVERY
         * @return this builder
         */
        @NonNull
        public Builder deliveryFeeCentavos(long value) {
            this.deliveryFeeCentavos = value;
            return this;
        }

        /**
         * Sets the Fetch and Refill fee.
         *
         * @param value centavos, zero unless FETCH_REFILL
         * @return this builder
         */
        @NonNull
        public Builder fetchFeeCentavos(long value) {
            this.fetchFeeCentavos = value;
            return this;
        }

        /**
         * Sets the deposit for borrowed gallons.
         *
         * @param value centavos
         * @return this builder
         */
        @NonNull
        public Builder depositCentavos(long value) {
            this.depositCentavos = value;
            return this;
        }

        /**
         * Sets the number of borrowed station gallons.
         *
         * @param value zero or more
         * @return this builder
         */
        @NonNull
        public Builder borrowedGallons(int value) {
            this.borrowedGallons = value;
            return this;
        }

        /**
         * Sets the time slot.
         *
         * @param start the slot start, or null for none
         * @param end the slot end, or null for none (both or neither)
         * @return this builder
         */
        @NonNull
        public Builder slot(@Nullable Instant start, @Nullable Instant end) {
            this.slotStart = start;
            this.slotEnd = end;
            return this;
        }

        /**
         * Sets the delivery address snapshot.
         *
         * @param value the address, or null for pickup
         * @return this builder
         */
        @NonNull
        public Builder deliveryAddress(@Nullable Address value) {
            this.deliveryAddress = value;
            return this;
        }

        /**
         * Sets the cancellation time (only for a CANCELLED order).
         *
         * @param value the instant, or null
         * @return this builder
         */
        @NonNull
        public Builder cancelledAt(@Nullable Instant value) {
            this.cancelledAt = value;
            return this;
        }

        /**
         * Sets the decline reason (only for a DECLINED order).
         *
         * @param value the reason, or null
         * @return this builder
         */
        @NonNull
        public Builder declineReason(@Nullable DeclineReason value) {
            this.declineReason = value;
            return this;
        }

        /**
         * Sets the decline note (only for a DECLINED order; may be empty unless the reason needs one).
         *
         * @param value the note, or null
         * @return this builder
         */
        @NonNull
        public Builder declineNote(@Nullable String value) {
            this.declineNote = value == null ? null : ModelValidation.note(value);
            return this;
        }

        /**
         * Sets the rider note the buyer sees (at most 120 characters; blank means none).
         *
         * @param value the note, or null
         * @return this builder
         */
        @NonNull
        public Builder riderNote(@Nullable String value) {
            this.riderNote = value;
            return this;
        }

        /**
         * Sets the schedule that created the order.
         *
         * @param value the schedule id; required for SCHEDULE orders and null for every other channel
         * @return this builder
         */
        @NonNull
        public Builder scheduleId(@Nullable String value) {
            this.scheduleId = value;
            return this;
        }

        /**
         * Sets when the order was completed.
         *
         * @param value the instant, or null when not completed (or not yet backfilled)
         * @return this builder
         */
        @NonNull
        public Builder completedAt(@Nullable Instant value) {
            this.completedAt = value;
            return this;
        }

        /**
         * Sets the server time of the order's latest event.
         *
         * @param value the instant, or null when unknown
         * @return this builder
         */
        @NonNull
        public Builder eventAt(@Nullable Instant value) {
            this.eventAt = value;
            return this;
        }

        /**
         * Builds the order.
         *
         * @return the order
         * @throws IllegalArgumentException if a rule is broken
         * @throws NullPointerException if a required value is missing
         */
        @NonNull
        public Order build() {
            return new Order(this);
        }
    }
}
