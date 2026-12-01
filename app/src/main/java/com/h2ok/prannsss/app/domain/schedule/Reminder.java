package com.h2ok.prannsss.app.domain.schedule;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.h2ok.prannsss.app.domain.model.Fulfilment;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * One delivery reminder: when to show it (the evening before) and what it says. Plain data; the
 * worker turns it into a notification with strings from resources. Immutable.
 */
public final class Reminder {

    /** One line of the items summary, for example 3 x "Round 5 gal Purified". */
    public static final class Item {

        private final String name;
        private final int quantity;

        /**
         * Creates an item.
         *
         * @param name the product name, required
         * @param quantity above zero
         */
        public Item(@NonNull String name, int quantity) {
            this.name = Objects.requireNonNull(name, "name");
            if (quantity <= 0) {
                throw new IllegalArgumentException("quantity must be above zero: " + quantity);
            }
            this.quantity = quantity;
        }

        /**
         * Returns the product name.
         *
         * @return the name
         */
        @NonNull
        public String getName() {
            return name;
        }

        /**
         * Returns how many.
         *
         * @return above zero
         */
        public int getQuantity() {
            return quantity;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof Item)) {
                return false;
            }
            Item other = (Item) o;
            return quantity == other.quantity && name.equals(other.name);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, quantity);
        }

        @Override
        public String toString() {
            return quantity + " x " + name;
        }
    }

    private final Instant remindAt;
    private final LocalDate deliveryDate;
    private final String scheduleId;
    private final String orderId;
    private final Fulfilment fulfilment;
    private final String window;
    private final List<Item> items;

    /**
     * Creates a reminder.
     *
     * @param remindAt when to show it, required
     * @param deliveryDate the delivery date, required
     * @param scheduleId the schedule, required
     * @param orderId the order if it already exists, or null
     * @param fulfilment DELIVERY or FETCH_REFILL, required
     * @param window the time window text such as {@code 08:00-10:00}, required
     * @param items what is delivered, required
     */
    public Reminder(@NonNull Instant remindAt, @NonNull LocalDate deliveryDate, @NonNull String scheduleId,
            @Nullable String orderId, @NonNull Fulfilment fulfilment, @NonNull String window,
            @NonNull List<Item> items) {
        this.remindAt = Objects.requireNonNull(remindAt, "remindAt");
        this.deliveryDate = Objects.requireNonNull(deliveryDate, "deliveryDate");
        this.scheduleId = Objects.requireNonNull(scheduleId, "scheduleId");
        this.orderId = orderId;
        this.fulfilment = Objects.requireNonNull(fulfilment, "fulfilment");
        this.window = Objects.requireNonNull(window, "window");
        this.items = List.copyOf(Objects.requireNonNull(items, "items"));
    }

    /**
     * Returns when the notification should fire.
     *
     * @return the instant (the evening before at the station's reminder time)
     */
    @NonNull
    public Instant getRemindAt() {
        return remindAt;
    }

    /**
     * Returns the delivery date.
     *
     * @return the date in the station's zone
     */
    @NonNull
    public LocalDate getDeliveryDate() {
        return deliveryDate;
    }

    /**
     * Returns the schedule.
     *
     * @return the schedule id
     */
    @NonNull
    public String getScheduleId() {
        return scheduleId;
    }

    /**
     * Returns the order, when it already exists.
     *
     * @return the order id, or null
     */
    @Nullable
    public String getOrderId() {
        return orderId;
    }

    /**
     * Returns the fulfilment.
     *
     * @return DELIVERY or FETCH_REFILL
     */
    @NonNull
    public Fulfilment getFulfilment() {
        return fulfilment;
    }

    /**
     * Returns the time window text.
     *
     * @return for example {@code 08:00-10:00}
     */
    @NonNull
    public String getWindow() {
        return window;
    }

    /**
     * Returns what is delivered.
     *
     * @return the items, in order
     */
    @NonNull
    public List<Item> getItems() {
        return items;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Reminder)) {
            return false;
        }
        Reminder other = (Reminder) o;
        return remindAt.equals(other.remindAt) && deliveryDate.equals(other.deliveryDate)
                && scheduleId.equals(other.scheduleId) && Objects.equals(orderId, other.orderId)
                && fulfilment == other.fulfilment && window.equals(other.window) && items.equals(other.items);
    }

    @Override
    public int hashCode() {
        return Objects.hash(remindAt, deliveryDate, scheduleId, orderId, fulfilment, window, items);
    }

    @Override
    public String toString() {
        return "Reminder{" + remindAt + " for " + deliveryDate + " " + scheduleId + '}';
    }
}
