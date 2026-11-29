package com.h2ok.prannsss.app.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.util.Objects;

/**
 * A stock item such as purified water or caps. On-hand may go negative after sales. Immutable.
 */
public final class InventoryItem {

    private final String id;
    private final String name;
    private final QuantityUnit unit;
    private final Quantity onHand;
    private final Quantity reorderLevel;
    private final Instant lastStockInAt;

    private InventoryItem(String id, String name, QuantityUnit unit, Quantity onHand, Quantity reorderLevel,
            Instant lastStockInAt) {
        this.id = id;
        this.name = name;
        this.unit = unit;
        this.onHand = onHand;
        this.reorderLevel = reorderLevel;
        this.lastStockInAt = lastStockInAt;
    }

    /**
     * Creates an inventory item.
     *
     * @param id the document id, required, not blank
     * @param name the display name, required, 1 to 40 characters
     * @param unit the counting unit, required
     * @param onHand the amount on hand, required, may be negative
     * @param reorderLevel the level that triggers Low, required, zero or more
     * @param lastStockInAt the time of the last stock in, or null if none
     * @return the inventory item
     * @throws IllegalArgumentException if a text is invalid or the reorder level is negative
     */
    @NonNull
    public static InventoryItem of(String id, String name, @NonNull QuantityUnit unit, @NonNull Quantity onHand,
            @NonNull Quantity reorderLevel, @Nullable Instant lastStockInAt) {
        Objects.requireNonNull(unit, "unit");
        Objects.requireNonNull(onHand, "onHand");
        Objects.requireNonNull(reorderLevel, "reorderLevel");
        if (reorderLevel.isNegative()) {
            throw new IllegalArgumentException("reorderLevel must be >= 0: " + reorderLevel);
        }
        return new InventoryItem(ModelValidation.id(id, "id"), ModelValidation.name(name, "name"),
                unit, onHand, reorderLevel, lastStockInAt);
    }

    /**
     * Returns a copy with a new on-hand amount.
     *
     * @param value the amount on hand, required
     * @return a new inventory item
     */
    public InventoryItem withOnHand(@NonNull Quantity value) {
        return new InventoryItem(id, name, unit, Objects.requireNonNull(value, "onHand"), reorderLevel,
                lastStockInAt);
    }

    /**
     * Returns a copy with a new reorder level.
     *
     * @param value the level, required, zero or more
     * @return a new inventory item
     * @throws IllegalArgumentException if the level is negative
     */
    public InventoryItem withReorderLevel(@NonNull Quantity value) {
        return of(id, name, unit, onHand, value, lastStockInAt);
    }

    /**
     * Returns a copy with the time of the last stock in.
     *
     * @param value the time, or null
     * @return a new inventory item
     */
    public InventoryItem withLastStockInAt(@Nullable Instant value) {
        return new InventoryItem(id, name, unit, onHand, reorderLevel, value);
    }

    /**
     * Returns the document id.
     *
     * @return the id
     */
    public String getId() {
        return id;
    }

    /**
     * Returns the display name.
     *
     * @return for example {@code Purified water}
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the counting unit.
     *
     * @return liters or pieces
     */
    @NonNull
    public QuantityUnit getUnit() {
        return unit;
    }

    /**
     * Returns the amount on hand.
     *
     * @return the quantity, may be negative
     */
    @NonNull
    public Quantity getOnHand() {
        return onHand;
    }

    /**
     * Returns the reorder level.
     *
     * @return the quantity, zero or more
     */
    @NonNull
    public Quantity getReorderLevel() {
        return reorderLevel;
    }

    /**
     * Returns the time of the last stock in.
     *
     * @return the instant, or null when nothing was ever stocked in
     */
    @Nullable
    public Instant getLastStockInAt() {
        return lastStockInAt;
    }

    /**
     * Tells whether the item is under its reorder level. An item with a reorder level of zero is
     * never low.
     *
     * @return true when on hand is below a positive reorder level
     */
    public boolean isLow() {
        return reorderLevel.isPositive() && onHand.compareTo(reorderLevel) < 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof InventoryItem)) {
            return false;
        }
        InventoryItem other = (InventoryItem) o;
        return id.equals(other.id)
                && name.equals(other.name)
                && unit == other.unit
                && onHand.equals(other.onHand)
                && reorderLevel.equals(other.reorderLevel)
                && Objects.equals(lastStockInAt, other.lastStockInAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, unit, onHand, reorderLevel, lastStockInAt);
    }

    @Override
    public String toString() {
        return "InventoryItem{" + id + ", " + name + ", " + onHand.toPlainString() + unit.getSymbol() + "}";
    }
}
