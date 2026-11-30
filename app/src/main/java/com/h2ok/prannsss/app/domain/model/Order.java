package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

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
 */
public final class Order {

    /** Id of an order that has not been saved yet; the repository replaces it with a real id. */
    public static final String NEW_ID = "new";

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
        if (totalCentavos < subtotalCentavos) {
            throw new IllegalArgumentException("total " + totalCentavos + " is below subtotal " + subtotalCentavos);
        }
        if (status == OrderStatus.COMPLETED && paymentStatus == PaymentStatus.UNPAID) {
            throw new IllegalArgumentException("a COMPLETED order must be PAID or ON_CREDIT");
        }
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
                .stockUsed(stockUsed);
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
     * Returns the amount due (subtotal plus any fees).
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
                && stockUsed.equals(other.stockUsed);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, number, channel, fulfilment, status, paymentStatus, paymentMethod, paymentRef,
                cashReceivedCentavos, changeCentavos, lines, subtotalCentavos, totalCentavos, customerId,
                customerName, createdAt, voidReason, voidNote, voidedAt, statusHistory, stockUsed);
    }

    @Override
    public String toString() {
        return "Order{" + id + " " + number + " " + channel + " " + status + " " + paymentMethod + " "
                + paymentStatus + " total=" + totalCentavos + " lines=" + lines.size() + '}';
    }

    /** Collects the values of an {@link Order}; {@link #build()} checks every rule. */
    public static final class Builder {

        private String id = NEW_ID;
        private OrderNumber number;
        private Channel channel;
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
         * Sets the total, which must be at least the subtotal.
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
