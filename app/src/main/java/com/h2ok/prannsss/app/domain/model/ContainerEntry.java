package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.util.Objects;

/**
 * One row of the container ledger ({@code containerLedger}): gallons the station lent to or got back
 * from a customer, with the deposit. Immutable. {@link #getGallonsDelta()} is the change to the
 * customer's "gallons held".
 *
 * <p>The deposit is always a positive amount in centavos (or zero): for a LEND it is what was
 * charged, for a RETURN what is refunded.
 */
public final class ContainerEntry {

    /** Id of an entry that has not been saved yet. */
    public static final String NEW_ID = "new";

    private final String id;
    private final String customerId;
    private final ContainerEntryType type;
    private final int qty;
    private final long depositCentavos;
    private final String orderId;
    private final Instant at;

    private ContainerEntry(String id, String customerId, ContainerEntryType type, int qty,
            long depositCentavos, String orderId, Instant at) {
        this.id = ModelValidation.id(id, "id");
        this.customerId = ModelValidation.id(customerId, "customerId");
        this.type = Objects.requireNonNull(type, "type");
        if (qty < 1) {
            throw new IllegalArgumentException("qty must be >= 1: " + qty);
        }
        if (depositCentavos < 0) {
            throw new IllegalArgumentException("deposit must be >= 0: " + depositCentavos);
        }
        this.qty = qty;
        this.depositCentavos = depositCentavos;
        this.orderId = orderId;
        this.at = Objects.requireNonNull(at, "at");
    }

    /**
     * Creates a LEND entry.
     *
     * @param customerId the borrower, required
     * @param qty gallons lent, at least 1
     * @param depositCentavos the deposit charged, zero or more
     * @param orderId the order the gallons went out with, or null
     * @param at when, required
     * @return a new entry with id {@link #NEW_ID}
     */
    @NonNull
    public static ContainerEntry lend(@NonNull String customerId, int qty, long depositCentavos,
            @Nullable String orderId, @NonNull Instant at) {
        return new ContainerEntry(NEW_ID, customerId, ContainerEntryType.LEND, qty, depositCentavos, orderId, at);
    }

    /**
     * Creates a RETURN entry.
     *
     * @param customerId the customer, required
     * @param qty gallons returned, at least 1
     * @param depositCentavos the deposit refunded, zero or more
     * @param orderId the related order, or null
     * @param at when, required
     * @return a new entry with id {@link #NEW_ID}
     */
    @NonNull
    public static ContainerEntry returned(@NonNull String customerId, int qty, long depositCentavos,
            @Nullable String orderId, @NonNull Instant at) {
        return new ContainerEntry(NEW_ID, customerId, ContainerEntryType.RETURN, qty, depositCentavos, orderId, at);
    }

    /**
     * Rebuilds a saved entry (used by data mappers).
     *
     * @param id the document id
     * @param customerId the customer
     * @param type LEND or RETURN
     * @param qty gallons, at least 1
     * @param depositCentavos the deposit, zero or more
     * @param orderId the related order, or null
     * @param at when
     * @return the entry
     */
    @NonNull
    public static ContainerEntry restore(@NonNull String id, @NonNull String customerId,
            @NonNull ContainerEntryType type, int qty, long depositCentavos, @Nullable String orderId,
            @NonNull Instant at) {
        return new ContainerEntry(id, customerId, type, qty, depositCentavos, orderId, at);
    }

    /**
     * Returns a copy with another id.
     *
     * @param value the id, required
     * @return a new entry
     */
    @NonNull
    public ContainerEntry withId(@NonNull String value) {
        return new ContainerEntry(value, customerId, type, qty, depositCentavos, orderId, at);
    }

    /**
     * Returns a copy linked to an order.
     *
     * @param value the order id, required
     * @return a new entry
     */
    @NonNull
    public ContainerEntry withOrderId(@NonNull String value) {
        return new ContainerEntry(id, customerId, type, qty, depositCentavos,
                Objects.requireNonNull(value, "orderId"), at);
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
     * Returns the customer.
     *
     * @return the customer id
     */
    @NonNull
    public String getCustomerId() {
        return customerId;
    }

    /**
     * Returns the kind of entry.
     *
     * @return LEND or RETURN
     */
    @NonNull
    public ContainerEntryType getType() {
        return type;
    }

    /**
     * Returns the number of gallons.
     *
     * @return at least 1
     */
    public int getQty() {
        return qty;
    }

    /**
     * Returns the deposit charged (LEND) or refunded (RETURN).
     *
     * @return centavos, zero or more
     */
    public long getDepositCentavos() {
        return depositCentavos;
    }

    /**
     * Returns the related order.
     *
     * @return the order id, or null
     */
    @Nullable
    public String getOrderId() {
        return orderId;
    }

    /**
     * Returns when the entry happened.
     *
     * @return the instant
     */
    @NonNull
    public Instant getAt() {
        return at;
    }

    /**
     * Returns the change to the customer's gallons held.
     *
     * @return {@code +qty} for a LEND, {@code -qty} for a RETURN
     */
    public int getGallonsDelta() {
        return type == ContainerEntryType.LEND ? qty : -qty;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ContainerEntry)) {
            return false;
        }
        ContainerEntry other = (ContainerEntry) o;
        return id.equals(other.id) && customerId.equals(other.customerId) && type == other.type
                && qty == other.qty && depositCentavos == other.depositCentavos
                && Objects.equals(orderId, other.orderId) && at.equals(other.at);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, customerId, type, qty, depositCentavos, orderId, at);
    }

    @Override
    public String toString() {
        return "ContainerEntry{" + type + " " + qty + " deposit=" + depositCentavos + " customer=" + customerId
                + " order=" + orderId + '}';
    }
}
