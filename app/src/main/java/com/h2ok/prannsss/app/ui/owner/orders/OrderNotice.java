package com.h2ok.prannsss.app.ui.owner.orders;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * A one-time message about what happened to an order, such as "WR-0043 accepted" or "This order
 * changed on another device". The screens turn it into text with {@link OwnerOrderTexts}.
 * Immutable.
 */
public final class OrderNotice {

    /** What the message says. */
    public enum Kind {
        /** The order was accepted. */
        ACCEPTED(false),
        /** The order is being prepared. */
        PREPARING(false),
        /** The order is out for delivery. */
        OUT_FOR_DELIVERY(false),
        /** The order is ready for pickup. */
        READY_FOR_PICKUP(false),
        /** The order was completed. */
        COMPLETED(false),
        /** The order was declined. */
        DECLINED(false),
        /** The order was voided. */
        VOIDED(false),
        /** The rider note was saved. */
        RIDER_NOTE_SAVED(false),
        /** The action needs an internet connection. */
        NEEDS_INTERNET(true),
        /** Someone else already changed the order. */
        STALE(true),
        /** The customer's credit does not allow putting the order on utang. */
        CREDIT_REFUSED(true),
        /** The action failed for another reason. */
        FAILED(true);

        private final boolean error;

        Kind(boolean error) {
            this.error = error;
        }

        /**
         * Tells whether the message reports a problem.
         *
         * @return true when the action did not go through
         */
        public boolean isError() {
            return error;
        }
    }

    private final Kind kind;
    private final String orderNumber;

    private OrderNotice(Kind kind, String orderNumber) {
        this.kind = kind;
        this.orderNumber = orderNumber;
    }

    /**
     * Creates a message.
     *
     * @param kind what happened, required
     * @param orderNumber the order number text such as {@code WR-0043}, required
     * @return the message
     */
    @NonNull
    public static OrderNotice of(@NonNull Kind kind, @NonNull String orderNumber) {
        return new OrderNotice(Objects.requireNonNull(kind, "kind"),
                Objects.requireNonNull(orderNumber, "orderNumber"));
    }

    /**
     * Returns what happened.
     *
     * @return the kind
     */
    @NonNull
    public Kind getKind() {
        return kind;
    }

    /**
     * Returns the order number text.
     *
     * @return for example {@code WR-0043}
     */
    @NonNull
    public String getOrderNumber() {
        return orderNumber;
    }

    /**
     * Tells whether the message reports a problem.
     *
     * @return true when the action did not go through
     */
    public boolean isError() {
        return kind.isError();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof OrderNotice)) {
            return false;
        }
        OrderNotice other = (OrderNotice) o;
        return kind == other.kind && orderNumber.equals(other.orderNumber);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, orderNumber);
    }

    @NonNull
    @Override
    public String toString() {
        return "OrderNotice{" + kind + " " + orderNumber + '}';
    }
}
