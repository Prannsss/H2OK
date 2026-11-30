package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.util.Objects;

/**
 * One stock change: a stock in or a manual adjustment. Every rule is checked when the movement is
 * built, so an invalid movement cannot exist. Immutable.
 * Create with {@link #stockIn} or {@link #adjust}; {@link #withId} sets the id after saving.
 */
public final class StockMovement {

    private final String id;
    private final String itemId;
    private final StockMovementType type;
    private final Quantity qty;
    private final Long costCentavos;
    private final AdjustReason reason;
    private final String note;
    private final Instant at;

    private StockMovement(@Nullable String id, String itemId, StockMovementType type, Quantity qty,
            @Nullable Long costCentavos, @Nullable AdjustReason reason, String note, Instant at) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(qty, "qty");
        Objects.requireNonNull(at, "at");
        if (type == StockMovementType.IN && !qty.isPositive()) {
            throw new IllegalArgumentException("stock in quantity must be above zero: " + qty);
        }
        if (type == StockMovementType.ADJUST && qty.isZero()) {
            throw new IllegalArgumentException("adjust quantity must not be zero");
        }
        if (type == StockMovementType.SALE && !qty.isNegative()) {
            throw new IllegalArgumentException("a sale takes stock out, quantity must be below zero: " + qty);
        }
        if (type == StockMovementType.VOID_REVERSAL && !qty.isPositive()) {
            throw new IllegalArgumentException("a void reversal puts stock back, quantity must be above zero: " + qty);
        }
        if (type == StockMovementType.ADJUST && reason == null) {
            throw new IllegalArgumentException("adjust needs a reason");
        }
        if (type != StockMovementType.ADJUST && reason != null) {
            throw new IllegalArgumentException("only an adjust carries a reason");
        }
        if (costCentavos != null) {
            if (type != StockMovementType.IN) {
                throw new IllegalArgumentException("only a stock in carries a cost");
            }
            if (costCentavos < 0) {
                throw new IllegalArgumentException("costCentavos must be >= 0: " + costCentavos);
            }
        }
        this.id = id;
        this.itemId = itemId;
        this.type = type;
        this.qty = qty;
        this.costCentavos = costCentavos;
        this.reason = reason;
        this.note = note;
        this.at = at;
    }

    /**
     * Records stock received.
     *
     * @param itemId the inventory item id, required
     * @param qty the amount received, required, above zero
     * @param costCentavos the total cost in centavos, or null when unknown, otherwise zero or more
     * @param at when it was received, required
     * @param note a free-text note, may be empty, at most 200 characters
     * @return the movement, without an id until it is saved
     * @throws IllegalArgumentException if a rule is broken
     */
    @NonNull
    public static StockMovement stockIn(String itemId, @NonNull Quantity qty, @Nullable Long costCentavos,
            @NonNull Instant at, String note) {
        return new StockMovement(null, ModelValidation.id(itemId, "itemId"), StockMovementType.IN, qty,
                costCentavos, null, ModelValidation.note(note), at);
    }

    /**
     * Records a manual correction. The reason is required.
     *
     * @param itemId the inventory item id, required
     * @param qty the signed change, required, not zero (negative removes stock)
     * @param reason why, required
     * @param note a free-text note, may be empty, at most 200 characters
     * @param at when it happened, required
     * @return the movement, without an id until it is saved
     * @throws IllegalArgumentException if a rule is broken
     */
    @NonNull
    public static StockMovement adjust(String itemId, @NonNull Quantity qty, @NonNull AdjustReason reason,
            String note, @NonNull Instant at) {
        return new StockMovement(null, ModelValidation.id(itemId, "itemId"), StockMovementType.ADJUST, qty,
                null, Objects.requireNonNull(reason, "reason"), ModelValidation.note(note), at);
    }

    /**
     * Records stock used by a sale (taken out of stock).
     *
     * @param itemId the inventory item id
     * @param used the amount used, above zero; stored as a negative movement
     * @param note optional note, e.g. the order number
     * @param at when it happened
     * @return the movement
     */
    @NonNull
    public static StockMovement sale(String itemId, @NonNull Quantity used, String note,
            @NonNull Instant at) {
        Objects.requireNonNull(used, "used");
        return new StockMovement(null, itemId, StockMovementType.SALE, used.negate(), null, null,
                note, at);
    }

    /**
     * Puts back stock taken by a sale that was voided.
     *
     * @param itemId the inventory item id
     * @param returned the amount returned, above zero
     * @param note optional note, e.g. the void reason
     * @param at when it happened
     * @return the movement
     */
    @NonNull
    public static StockMovement voidReversal(String itemId, @NonNull Quantity returned, String note,
            @NonNull Instant at) {
        return new StockMovement(null, itemId, StockMovementType.VOID_REVERSAL, returned, null, null,
                note, at);
    }

    /**
     * Rebuilds a stored movement exactly as saved (for the data layer). All rules still apply.
     *
     * @param id the stored id
     * @param itemId the inventory item id
     * @param type the movement type
     * @param qty the signed quantity
     * @param costCentavos the cost (stock in only)
     * @param reason the reason (adjust only)
     * @param note the note
     * @param at when it happened
     * @return the movement
     */
    @NonNull
    public static StockMovement restore(@NonNull String id, String itemId,
            @NonNull StockMovementType type, @NonNull Quantity qty, @Nullable Long costCentavos,
            @Nullable AdjustReason reason, String note, @NonNull Instant at) {
        Objects.requireNonNull(id, "id");
        return new StockMovement(id, itemId, type, qty, costCentavos, reason, note, at);
    }

    /**
     * Returns a copy with the document id, used after the movement is saved.
     *
     * @param value the id, required, not blank
     * @return a new movement with the id
     */
    @NonNull
    public StockMovement withId(String value) {
        return new StockMovement(ModelValidation.id(value, "id"), itemId, type, qty, costCentavos, reason,
                note, at);
    }

    /**
     * Returns the document id.
     *
     * @return the id, or null before the movement is saved
     */
    @Nullable
    public String getId() {
        return id;
    }

    /**
     * Returns the inventory item this movement changes.
     *
     * @return the item id
     */
    public String getItemId() {
        return itemId;
    }

    /**
     * Returns the kind of movement.
     *
     * @return the type
     */
    @NonNull
    public StockMovementType getType() {
        return type;
    }

    /**
     * Returns the signed amount changed.
     *
     * @return the quantity, positive for stock in
     */
    @NonNull
    public Quantity getQty() {
        return qty;
    }

    /**
     * Returns the cost of a stock in.
     *
     * @return the cost in centavos, or null when unknown or not a stock in
     */
    @Nullable
    public Long getCostCentavos() {
        return costCentavos;
    }

    /**
     * Returns the reason of an adjust.
     *
     * @return the reason, or null for any other type
     */
    @Nullable
    public AdjustReason getReason() {
        return reason;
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
     * Returns when the change happened.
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
        if (!(o instanceof StockMovement)) {
            return false;
        }
        StockMovement other = (StockMovement) o;
        return Objects.equals(id, other.id)
                && itemId.equals(other.itemId)
                && type == other.type
                && qty.equals(other.qty)
                && Objects.equals(costCentavos, other.costCentavos)
                && reason == other.reason
                && note.equals(other.note)
                && at.equals(other.at);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, itemId, type, qty, costCentavos, reason, note, at);
    }

    @Override
    public String toString() {
        return "StockMovement{" + type + ", " + itemId + ", " + qty.toPlainString() + ", at=" + at + "}";
    }
}
