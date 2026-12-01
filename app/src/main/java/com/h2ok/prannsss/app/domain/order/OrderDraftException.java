package com.h2ok.prannsss.app.domain.order;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Thrown when an {@link OrderDraft} cannot become an order. {@link #getReason()} says which rule
 * failed so the screen can show the right message. A product that is no longer sold is reported as
 * {@code NotOfferedException} and a credit problem as {@code CreditRefusedException}.
 */
public final class OrderDraftException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** The rule that failed. */
    public enum Reason {
        /** Nothing was chosen. */
        EMPTY,
        /** More than {@code Cart.MAX_LINES} different products. */
        TOO_MANY_LINES,
        /** Containers were chosen but no water type. */
        MISSING_WATER_TYPE,
        /** More borrowed gallons than 5-gallon containers. */
        BORROW_EXCEEDS_GALLONS,
        /** Delivery or Fetch and Refill without an address. */
        MISSING_ADDRESS,
        /** Delivery or Fetch and Refill without a time slot. */
        MISSING_SLOT,
        /** The chosen slot cannot be booked now; see the message for the cause. */
        SLOT_UNAVAILABLE,
        /** The customer record does not belong to the buyer. */
        CUSTOMER_MISMATCH
    }

    private final Reason reason;

    /**
     * Creates the exception.
     *
     * @param reason which rule failed, required
     * @param message a short developer-readable message, required
     */
    public OrderDraftException(@NonNull Reason reason, @NonNull String message) {
        super(Objects.requireNonNull(message, "message"));
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    /**
     * Returns which rule failed.
     *
     * @return the reason
     */
    @NonNull
    public Reason getReason() {
        return reason;
    }
}
