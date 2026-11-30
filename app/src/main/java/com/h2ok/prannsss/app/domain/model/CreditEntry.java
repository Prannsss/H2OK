package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.util.Objects;

/**
 * One row of a customer's utang ledger. Immutable.
 *
 * <p><b>Amount sign:</b> {@link #getAmountCentavos()} is the signed change to the customer's balance.
 * The data layer applies {@code balance += amount} (a {@code FieldValue.increment(amount)}).
 * {@link CreditEntryType#CHARGE} is always positive, {@link CreditEntryType#PAYMENT} always negative,
 * {@link CreditEntryType#ADJUST} either sign but never zero and always with a note.
 */
public final class CreditEntry {

    /** Id of an entry that has not been saved yet. */
    public static final String NEW_ID = "new";

    private final String id;
    private final String customerId;
    private final CreditEntryType type;
    private final long amountCentavos;
    private final String orderId;
    private final String note;
    private final Instant at;

    private CreditEntry(String id, String customerId, CreditEntryType type, long amountCentavos,
            String orderId, String note, Instant at) {
        this.id = ModelValidation.id(id, "id");
        this.customerId = ModelValidation.id(customerId, "customerId");
        this.type = Objects.requireNonNull(type, "type");
        this.note = ModelValidation.note(note == null ? "" : note);
        this.at = Objects.requireNonNull(at, "at");
        this.orderId = orderId;
        this.amountCentavos = amountCentavos;
        switch (type) {
            case CHARGE:
                if (amountCentavos <= 0) {
                    throw new IllegalArgumentException("a charge must be above zero: " + amountCentavos);
                }
                break;
            case PAYMENT:
                if (amountCentavos >= 0) {
                    throw new IllegalArgumentException("a payment must be below zero: " + amountCentavos);
                }
                break;
            case ADJUST:
                if (amountCentavos == 0) {
                    throw new IllegalArgumentException("an adjust must not be zero");
                }
                if (this.note.isEmpty()) {
                    throw new IllegalArgumentException("an adjust needs a note");
                }
                break;
            default:
                throw new IllegalArgumentException("Unknown type " + type);
        }
    }

    /**
     * Creates the charge for an utang sale.
     *
     * @param customerId the customer, required
     * @param amountCentavos the sale total, above zero (stored as is: positive)
     * @param note optional note
     * @param at when, required
     * @return the entry, with id {@link #NEW_ID} and no order id yet
     */
    @NonNull
    public static CreditEntry charge(@NonNull String customerId, long amountCentavos, @Nullable String note,
            @NonNull Instant at) {
        return new CreditEntry(NEW_ID, customerId, CreditEntryType.CHARGE, amountCentavos, null, note, at);
    }

    /**
     * Creates a correction.
     *
     * @param customerId the customer, required
     * @param amountCentavos the signed change to the balance, not zero
     * @param orderId the order it belongs to, or null
     * @param note why, required, not blank
     * @param at when, required
     * @return the entry, with id {@link #NEW_ID}
     */
    @NonNull
    public static CreditEntry adjust(@NonNull String customerId, long amountCentavos, @Nullable String orderId,
            @NonNull String note, @NonNull Instant at) {
        return new CreditEntry(NEW_ID, customerId, CreditEntryType.ADJUST, amountCentavos, orderId, note, at);
    }

    /**
     * Rebuilds a stored entry exactly as saved (for the data layer). All rules still apply.
     *
     * @param id the stored id
     * @param customerId the customer id
     * @param type the type
     * @param amountCentavos the signed amount
     * @param orderId the order id, or null
     * @param note the note, or null
     * @param at when
     * @return the entry
     */
    @NonNull
    public static CreditEntry restore(@NonNull String id, @NonNull String customerId,
            @NonNull CreditEntryType type, long amountCentavos, @Nullable String orderId, @Nullable String note,
            @NonNull Instant at) {
        return new CreditEntry(id, customerId, type, amountCentavos, orderId, note, at);
    }

    /**
     * Returns a copy linked to an order. The repository calls this with the saved order's id.
     *
     * @param value the order id, required
     * @return a new entry
     */
    @NonNull
    public CreditEntry withOrderId(@NonNull String value) {
        return new CreditEntry(id, customerId, type, amountCentavos, Objects.requireNonNull(value, "orderId"),
                note, at);
    }

    /**
     * Returns a copy with the document id, used after saving.
     *
     * @param value the id, required, not blank
     * @return a new entry
     */
    @NonNull
    public CreditEntry withId(@NonNull String value) {
        return new CreditEntry(value, customerId, type, amountCentavos, orderId, note, at);
    }

    /**
     * Returns the document id.
     *
     * @return the id, or {@link #NEW_ID} before saving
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
     * Returns the type.
     *
     * @return charge, payment or adjust
     */
    @NonNull
    public CreditEntryType getType() {
        return type;
    }

    /**
     * Returns the signed change to the customer's balance (see the class description).
     *
     * @return centavos; positive means the customer owes more
     */
    public long getAmountCentavos() {
        return amountCentavos;
    }

    /**
     * Returns the order this entry belongs to.
     *
     * @return the order id, or null when not tied to an order
     */
    @Nullable
    public String getOrderId() {
        return orderId;
    }

    /**
     * Returns the note.
     *
     * @return the note, never null, may be empty
     */
    @NonNull
    public String getNote() {
        return note;
    }

    /**
     * Returns when the entry was made.
     *
     * @return the instant
     */
    @NonNull
    public Instant getAt() {
        return at;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof CreditEntry)) {
            return false;
        }
        CreditEntry other = (CreditEntry) o;
        return id.equals(other.id) && customerId.equals(other.customerId) && type == other.type
                && amountCentavos == other.amountCentavos && Objects.equals(orderId, other.orderId)
                && note.equals(other.note) && at.equals(other.at);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, customerId, type, amountCentavos, orderId, note, at);
    }

    @Override
    public String toString() {
        return "CreditEntry{" + type + " " + amountCentavos + " customer=" + customerId + " order=" + orderId + '}';
    }
}
