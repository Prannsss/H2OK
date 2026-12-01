package com.h2ok.prannsss.app.domain.schedule;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.DeliverySlot;
import com.h2ok.prannsss.app.domain.model.Fulfilment;
import com.h2ok.prannsss.app.domain.model.PaymentMethod;
import com.h2ok.prannsss.app.domain.order.OrderDraft;
import com.h2ok.prannsss.app.domain.order.SlotOption;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * A buyer's repeating order: items, DELIVERY or FETCH_REFILL, an address snapshot, a daily time
 * window, the weekdays, weekly or every other week from a start date, and how it is paid. Immutable;
 * every rule is checked when it is built, so an invalid schedule cannot exist. Change it with the
 * {@code with...} methods or {@link #toBuilder()}, which return new schedules.
 *
 * <p>Rules: at least one item and at most {@code Cart.MAX_LINES} products (no borrowed gallons by
 * construction, decision D3); never PICKUP (D4); an address; at least one weekday; an interval of 1
 * or 2 weeks. The schedule stores the window ({@link DeliverySlot}), not a date: the date comes from
 * {@link Recurrence}. Money is not stored; each occurrence is priced when its order is created.
 *
 * <p>{@link #isActive()} is the on/off switch (paused when false). {@link #getSkipDate()} is the one
 * delivery date to leave out ("Skip next"); a skip date in the past is harmless.
 */
public final class Schedule {

    /** Id of a schedule that has not been saved yet; the repository replaces it with a real id. */
    public static final String NEW_ID = "new";

    /** The only intervals allowed: every week, or every other week. */
    public static final int MAX_INTERVAL_WEEKS = 2;

    private final String id;
    private final String buyerUid;
    private final String customerId;
    private final String customerName;
    private final ScheduleItems items;
    private final Fulfilment fulfilment;
    private final Address address;
    private final DeliverySlot slot;
    private final Set<DayOfWeek> daysOfWeek;
    private final int intervalWeeks;
    private final LocalDate startDate;
    private final PaymentMethod paymentMethod;
    private final boolean active;
    private final LocalDate skipDate;
    private final Instant createdAt;
    private final Instant updatedAt;

    private Schedule(Builder b) {
        this.id = requireText(b.id, "id");
        this.buyerUid = requireText(b.buyerUid, "buyerUid");
        this.customerId = requireText(b.customerId, "customerId");
        this.customerName = Objects.requireNonNull(b.customerName, "customerName");
        this.items = Objects.requireNonNull(b.items, "items");
        this.fulfilment = Objects.requireNonNull(b.fulfilment, "fulfilment");
        if (fulfilment == Fulfilment.PICKUP) {
            throw new IllegalArgumentException("a schedule is DELIVERY or FETCH_REFILL, not PICKUP");
        }
        this.address = Objects.requireNonNull(b.address, "address").toBuilder().id(null).isDefault(false).build();
        this.slot = Objects.requireNonNull(b.slot, "slot");
        Objects.requireNonNull(b.daysOfWeek, "daysOfWeek");
        if (b.daysOfWeek.isEmpty()) {
            throw new IllegalArgumentException("a schedule needs at least one weekday");
        }
        this.daysOfWeek = Collections.unmodifiableSet(EnumSet.copyOf(b.daysOfWeek));
        if (b.intervalWeeks < 1 || b.intervalWeeks > MAX_INTERVAL_WEEKS) {
            throw new IllegalArgumentException("intervalWeeks must be 1 or 2: " + b.intervalWeeks);
        }
        this.intervalWeeks = b.intervalWeeks;
        this.startDate = Objects.requireNonNull(b.startDate, "startDate");
        this.paymentMethod = Objects.requireNonNull(b.paymentMethod, "paymentMethod");
        this.active = b.active;
        this.skipDate = b.skipDate;
        this.createdAt = Objects.requireNonNull(b.createdAt, "createdAt");
        this.updatedAt = Objects.requireNonNull(b.updatedAt, "updatedAt");
    }

    private static String requireText(String value, String field) {
        Objects.requireNonNull(value, field);
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }

    /**
     * Starts a builder.
     *
     * @return a builder with id {@link #NEW_ID}, active, weekly, paid in CASH
     */
    @NonNull
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Returns a builder pre-filled with this schedule.
     *
     * @return a new builder
     */
    @NonNull
    public Builder toBuilder() {
        return new Builder().id(id).buyerUid(buyerUid).customer(customerId, customerName).items(items)
                .fulfilment(fulfilment).address(address).slot(slot).daysOfWeek(daysOfWeek)
                .intervalWeeks(intervalWeeks).startDate(startDate).paymentMethod(paymentMethod)
                .active(active).skipDate(skipDate).createdAt(createdAt).updatedAt(updatedAt);
    }

    /**
     * Returns a copy with another id, used after the schedule is saved.
     *
     * @param value the id, required, not blank
     * @return a new schedule
     */
    @NonNull
    public Schedule withId(@NonNull String value) {
        return toBuilder().id(value).build();
    }

    /**
     * Pauses or resumes the schedule. A paused schedule creates no orders and no reminders.
     *
     * @param value true for on, false for paused
     * @param at the time of the change, becomes {@link #getUpdatedAt()}
     * @return a new schedule
     */
    @NonNull
    public Schedule withActive(boolean value, @NonNull Instant at) {
        return toBuilder().active(value).updatedAt(Objects.requireNonNull(at, "at")).build();
    }

    /**
     * Sets or clears the one date to leave out.
     *
     * @param date the date to skip, or null to clear the skip
     * @param at the time of the change, required
     * @return a new schedule
     */
    @NonNull
    public Schedule withSkipDate(@Nullable LocalDate date, @NonNull Instant at) {
        return toBuilder().skipDate(date).updatedAt(Objects.requireNonNull(at, "at")).build();
    }

    /**
     * Skips the next delivery that can still be skipped: the first delivery date from today on that
     * has no order yet, ignoring any earlier skip (so tapping twice skips the same date). Today
     * counts only while its window can still be booked.
     *
     * @param now the current moment, required
     * @param datesWithOrders dates that already have an order for this schedule, required (see
     *        {@link ScheduledOrderIds#datesOf})
     * @return the schedule with its skip date set, or empty when there is nothing to skip
     */
    @NonNull
    public Optional<Schedule> skippingNext(@NonNull Instant now, @NonNull Set<LocalDate> datesWithOrders) {
        return Recurrence.nextSkippableDate(this, now, datesWithOrders)
                .map(date -> withSkipDate(date, now));
    }

    /**
     * Builds the {@link OrderDraft} for one occurrence (slot on {@code date}, no borrowed gallons),
     * so the New order pricer can price it and the editor can show a total.
     *
     * @param date the delivery date, required
     * @return the draft
     */
    @NonNull
    public OrderDraft toOrderDraft(@NonNull LocalDate date) {
        return items.toOrderDraft(fulfilment, address, SlotOption.of(date, slot), paymentMethod);
    }

    /**
     * Returns the document id.
     *
     * @return the id, or {@link #NEW_ID}
     */
    @NonNull
    public String getId() {
        return id;
    }

    /**
     * Returns the owner of the schedule.
     *
     * @return the buyer's Firebase uid
     */
    @NonNull
    public String getBuyerUid() {
        return buyerUid;
    }

    /**
     * Returns the customer record id (the same as the buyer uid for app buyers).
     *
     * @return the customer id
     */
    @NonNull
    public String getCustomerId() {
        return customerId;
    }

    /**
     * Returns the customer's name as it was when the schedule was saved.
     *
     * @return the name
     */
    @NonNull
    public String getCustomerName() {
        return customerName;
    }

    /**
     * Returns what is delivered each time.
     *
     * @return the items
     */
    @NonNull
    public ScheduleItems getItems() {
        return items;
    }

    /**
     * Returns how the order is fulfilled.
     *
     * @return DELIVERY or FETCH_REFILL
     */
    @NonNull
    public Fulfilment getFulfilment() {
        return fulfilment;
    }

    /**
     * Returns the address snapshot (without id and default flag).
     *
     * @return the address
     */
    @NonNull
    public Address getAddress() {
        return address;
    }

    /**
     * Returns the daily time window.
     *
     * @return the slot
     */
    @NonNull
    public DeliverySlot getSlot() {
        return slot;
    }

    /**
     * Returns the weekdays.
     *
     * @return one to seven days, unmodifiable
     */
    @NonNull
    public Set<DayOfWeek> getDaysOfWeek() {
        return daysOfWeek;
    }

    /**
     * Returns the interval.
     *
     * @return 1 (every week) or 2 (every other week)
     */
    public int getIntervalWeeks() {
        return intervalWeeks;
    }

    /**
     * Returns the first date the schedule may deliver on; the first "on" week is the week of this date.
     *
     * @return the start date in the station's time zone
     */
    @NonNull
    public LocalDate getStartDate() {
        return startDate;
    }

    /**
     * Returns how each occurrence is paid.
     *
     * @return CASH, UTANG, GCASH or MAYA (GCASH and MAYA are demo, auto-paid)
     */
    @NonNull
    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    /**
     * Tells whether the schedule is on.
     *
     * @return false when paused
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Returns the date to leave out.
     *
     * @return the skip date, or null
     */
    @Nullable
    public LocalDate getSkipDate() {
        return skipDate;
    }

    /**
     * Returns when the schedule was created.
     *
     * @return the instant
     */
    @NonNull
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the schedule last changed.
     *
     * @return the instant
     */
    @NonNull
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Schedule)) {
            return false;
        }
        Schedule other = (Schedule) o;
        return id.equals(other.id) && buyerUid.equals(other.buyerUid) && customerId.equals(other.customerId)
                && customerName.equals(other.customerName) && items.equals(other.items)
                && fulfilment == other.fulfilment && address.equals(other.address) && slot.equals(other.slot)
                && daysOfWeek.equals(other.daysOfWeek) && intervalWeeks == other.intervalWeeks
                && startDate.equals(other.startDate) && paymentMethod == other.paymentMethod
                && active == other.active && Objects.equals(skipDate, other.skipDate)
                && createdAt.equals(other.createdAt) && updatedAt.equals(other.updatedAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, buyerUid, customerId, customerName, items, fulfilment, address, slot,
                daysOfWeek, intervalWeeks, startDate, paymentMethod, active, skipDate, createdAt, updatedAt);
    }

    @Override
    public String toString() {
        return "Schedule{" + id + " " + fulfilment + " " + daysOfWeek + " every " + intervalWeeks + "w from "
                + startDate + " " + slot.display() + " " + paymentMethod + (active ? "" : " paused") + '}';
    }

    /** Collects the values of a {@link Schedule}; {@link #build()} checks every rule. */
    public static final class Builder {

        private String id = NEW_ID;
        private String buyerUid;
        private String customerId;
        private String customerName;
        private ScheduleItems items;
        private Fulfilment fulfilment;
        private Address address;
        private DeliverySlot slot;
        private Set<DayOfWeek> daysOfWeek = Set.of();
        private int intervalWeeks = 1;
        private LocalDate startDate;
        private PaymentMethod paymentMethod = PaymentMethod.CASH;
        private boolean active = true;
        private LocalDate skipDate;
        private Instant createdAt;
        private Instant updatedAt;

        private Builder() {
        }

        /**
         * Sets the id.
         *
         * @param value the id, {@link #NEW_ID} for a new schedule
         * @return this builder
         */
        @NonNull
        public Builder id(@NonNull String value) {
            this.id = value;
            return this;
        }

        /**
         * Sets the owner.
         *
         * @param value the buyer's uid
         * @return this builder
         */
        @NonNull
        public Builder buyerUid(@NonNull String value) {
            this.buyerUid = value;
            return this;
        }

        /**
         * Sets the customer snapshot.
         *
         * @param id the customer id
         * @param name the customer name
         * @return this builder
         */
        @NonNull
        public Builder customer(@NonNull String id, @NonNull String name) {
            this.customerId = id;
            this.customerName = name;
            return this;
        }

        /**
         * Sets the items.
         *
         * @param value the items
         * @return this builder
         */
        @NonNull
        public Builder items(@NonNull ScheduleItems value) {
            this.items = value;
            return this;
        }

        /**
         * Sets the fulfilment.
         *
         * @param value DELIVERY or FETCH_REFILL
         * @return this builder
         */
        @NonNull
        public Builder fulfilment(@NonNull Fulfilment value) {
            this.fulfilment = value;
            return this;
        }

        /**
         * Sets the address.
         *
         * @param value the address
         * @return this builder
         */
        @NonNull
        public Builder address(@NonNull Address value) {
            this.address = value;
            return this;
        }

        /**
         * Sets the time window.
         *
         * @param value the slot
         * @return this builder
         */
        @NonNull
        public Builder slot(@NonNull DeliverySlot value) {
            this.slot = value;
            return this;
        }

        /**
         * Sets the weekdays.
         *
         * @param value at least one day
         * @return this builder
         */
        @NonNull
        public Builder daysOfWeek(@NonNull Set<DayOfWeek> value) {
            this.daysOfWeek = Set.copyOf(value);
            return this;
        }

        /**
         * Sets the interval.
         *
         * @param value 1 or 2
         * @return this builder
         */
        @NonNull
        public Builder intervalWeeks(int value) {
            this.intervalWeeks = value;
            return this;
        }

        /**
         * Sets the start date.
         *
         * @param value the first possible date
         * @return this builder
         */
        @NonNull
        public Builder startDate(@NonNull LocalDate value) {
            this.startDate = value;
            return this;
        }

        /**
         * Sets the payment method.
         *
         * @param value the method
         * @return this builder
         */
        @NonNull
        public Builder paymentMethod(@NonNull PaymentMethod value) {
            this.paymentMethod = value;
            return this;
        }

        /**
         * Sets the on/off switch.
         *
         * @param value false for paused
         * @return this builder
         */
        @NonNull
        public Builder active(boolean value) {
            this.active = value;
            return this;
        }

        /**
         * Sets the date to leave out.
         *
         * @param value the date, or null
         * @return this builder
         */
        @NonNull
        public Builder skipDate(@Nullable LocalDate value) {
            this.skipDate = value;
            return this;
        }

        /**
         * Sets the creation time.
         *
         * @param value the instant
         * @return this builder
         */
        @NonNull
        public Builder createdAt(@NonNull Instant value) {
            this.createdAt = value;
            return this;
        }

        /**
         * Sets the last change time.
         *
         * @param value the instant
         * @return this builder
         */
        @NonNull
        public Builder updatedAt(@NonNull Instant value) {
            this.updatedAt = value;
            return this;
        }

        /**
         * Builds the schedule.
         *
         * @return the schedule
         * @throws IllegalArgumentException if a rule is broken
         * @throws NullPointerException if a required value is missing
         */
        @NonNull
        public Schedule build() {
            return new Schedule(this);
        }
    }
}
